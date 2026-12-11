package effectie.instances.ce2

import cats.effect._
import effectie.core.CanBlock
import hedgehog._
import hedgehog.runner._

import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.{Executors, ThreadFactory}
import scala.concurrent.ExecutionContext

/** @author Kevin Lee
  * @since 2023-01-07
  */
object canBlockSpec extends Properties {
  override def tests: List[Test] =
    specs(
      "CanBlock[IO] from effectie.instances.ce2.canBlock",
      (blocker, contextShift) => canBlock.ioCanBlock(blocker, contextShift),
    ) ++
      specs(
        "CanBlock[IO] from effectie.instances.ce2.f.canBlock",
        (blocker, contextShift) => f.canBlock.syncCanBlock[IO](Sync[IO], contextShift, blocker),
      )

  private val ComputePrefix  = "effectie-test-compute-"
  private val BlockingPrefix = "effectie-test-blocking-"

  type MakeCanBlock = (Blocker, ContextShift[IO]) => CanBlock[IO]

  def specs(name: String, makeCanBlock: MakeCanBlock): List[Test] = List(
    property(s"test $name.blockingOf should return the value", testBlockingOfReturnsValue(makeCanBlock)),
    example(
      s"test $name.blockingOf should run on the Blocker and then go back to the ContextShift pool",
      testBlockingOfRunsOnBlocker(makeCanBlock),
    ),
    example(s"test $name.blockingOf should not run before the IO runs", testBlockingOfIsLazy(makeCanBlock)),
    example(s"test $name.blockingOf should return the error from the thunk", testBlockingOfReturnsError(makeCanBlock)),
  )

  @SuppressWarnings(Array("org.wartremover.warts.Throw"))
  def throwThrowable[A](throwable: => Throwable): A =
    throw throwable // scalafix:ok DisableSyntax.throw

  private def namedThreadFactory(prefix: String): ThreadFactory = new ThreadFactory {
    private val count = new AtomicInteger(0)

    override def newThread(r: Runnable): Thread = {
      val thread = new Thread(r, prefix + count.incrementAndGet().toString)
      thread.setDaemon(true)
      thread
    }
  }

  /** The ContextShift uses the compute pool and the Blocker uses the blocking pool.
    * Both pools have named threads, so a test can tell which pool runs the code.
    */
  private def withPools[A](makeCanBlock: MakeCanBlock)(test: (ContextShift[IO], CanBlock[IO]) => A): A = {
    val computeEs  = Executors.newFixedThreadPool(2, namedThreadFactory(ComputePrefix))
    val blockingEs = Executors.newCachedThreadPool(namedThreadFactory(BlockingPrefix))
    try {
      val contextShift = IO.contextShift(ExecutionContext.fromExecutorService(computeEs))
      val blocker      = Blocker.liftExecutorService(blockingEs)
      test(contextShift, makeCanBlock(blocker, contextShift))
    } finally {
      computeEs.shutdown()
      blockingEs.shutdown()
    }
  }

  private def currentThreadName(): String = Thread.currentThread().getName

  def testBlockingOfReturnsValue(makeCanBlock: MakeCanBlock): Property =
    for {
      n <- Gen.int(Range.linear(Int.MinValue, Int.MaxValue)).log("n")
    } yield withPools(makeCanBlock) { (_, canBlock) =>
      canBlock.blockingOf(n).unsafeRunSync() ==== n
    }

  def testBlockingOfRunsOnBlocker(makeCanBlock: MakeCanBlock): Result =
    withPools(makeCanBlock) { (contextShift, canBlock) =>
      (for {
        _        <- contextShift.shift
        before   <- IO(currentThreadName())
        blocking <- canBlock.blockingOf(currentThreadName())
        after    <- IO(currentThreadName())
      } yield Result.all(
        List(
          Result
            .assert(before.startsWith(ComputePrefix))
            .log(s"IO.delay before blockingOf should run on the compute pool, but it ran on $before"),
          Result
            .assert(blocking.startsWith(BlockingPrefix))
            .log(s"blockingOf should run on the Blocker, but it ran on $blocking"),
          Result
            .assert(after.startsWith(ComputePrefix))
            .log(s"IO.delay after blockingOf should run on the compute pool, but it ran on $after"),
        )
      )).unsafeRunSync()
    }

  def testBlockingOfIsLazy(makeCanBlock: MakeCanBlock): Result =
    withPools(makeCanBlock) { (_, canBlock) =>
      val counter       = new AtomicInteger(0)
      val io            = canBlock.blockingOf(counter.incrementAndGet())
      val beforeRunning = counter.get()
      val result        = io.unsafeRunSync()
      Result.all(
        List(
          (beforeRunning ==== 0).log("blockingOf should not run the thunk before the IO runs"),
          (result ==== 1).log("blockingOf should run the thunk once"),
          (counter.get() ==== 1).log("blockingOf should run the thunk once"),
        )
      )
    }

  def testBlockingOfReturnsError(makeCanBlock: MakeCanBlock): Result =
    withPools(makeCanBlock) { (_, canBlock) =>
      val expected = new RuntimeException("test error")
      val actual   = canBlock.blockingOf[Int](throwThrowable[Int](expected)).attempt.unsafeRunSync()
      actual ==== Left(expected)
    }

}
