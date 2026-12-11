package effectie.instances.ce3

import cats.effect._
import cats.effect.unsafe.IORuntime
import effectie.core.CanBlock
import hedgehog._
import hedgehog.runner._

import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.{Executors, ThreadFactory}
import scala.concurrent.ExecutionContext

/** @author Kevin Lee
  * @since 2023-01-08
  */
object canBlockSpec extends Properties {
  override def tests: List[Test] =
    specs("CanBlock[IO] from effectie.instances.ce3.canBlock", canBlock.ioCanBlock) ++
      specs("CanBlock[IO] from effectie.instances.ce3.f.canBlock", f.canBlock.syncCanBlock[IO])

  private val ComputePrefix  = "effectie-test-compute-"
  private val BlockingPrefix = "effectie-test-blocking-"

  def specs(name: String, canBlock: CanBlock[IO]): List[Test] = List(
    property(s"test $name.blockingOf should return the value", testBlockingOfReturnsValue(canBlock)),
    example(
      s"test $name.blockingOf should run on the blocking pool and then go back to the compute pool",
      testBlockingOfRunsOnBlockingPool(canBlock),
    ),
    example(s"test $name.blockingOf should not run before the IO runs", testBlockingOfIsLazy(canBlock)),
    example(s"test $name.blockingOf should return the error from the thunk", testBlockingOfReturnsError(canBlock)),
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

  /** The compute pool is not the WorkStealingThreadPool, so IO.blocking uses the blocking pool of the IORuntime.
    * Both pools have named threads, so a test can tell which pool runs the code.
    */
  private def withRuntime[A](test: IORuntime => A): A = {
    val computeEs  = Executors.newFixedThreadPool(2, namedThreadFactory(ComputePrefix))
    val blockingEs = Executors.newCachedThreadPool(namedThreadFactory(BlockingPrefix))
    val runtime    = IORuntime
      .builder()
      .setCompute(ExecutionContext.fromExecutorService(computeEs), () => computeEs.shutdown())
      .setBlocking(ExecutionContext.fromExecutorService(blockingEs), () => blockingEs.shutdown())
      .build()
    try test(runtime)
    finally runtime.shutdown()
  }

  private def currentThreadName(): String = Thread.currentThread().getName

  def testBlockingOfReturnsValue(canBlock: CanBlock[IO]): Property =
    for {
      n <- Gen.int(Range.linear(Int.MinValue, Int.MaxValue)).log("n")
    } yield withRuntime { implicit runtime =>
      canBlock.blockingOf(n).unsafeRunSync() ==== n
    }

  def testBlockingOfRunsOnBlockingPool(canBlock: CanBlock[IO]): Result =
    withRuntime { implicit runtime =>
      (for {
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
            .log(s"blockingOf should run on the blocking pool, but it ran on $blocking"),
          Result
            .assert(after.startsWith(ComputePrefix))
            .log(s"IO.delay after blockingOf should run on the compute pool, but it ran on $after"),
        )
      )).unsafeRunSync()
    }

  def testBlockingOfIsLazy(canBlock: CanBlock[IO]): Result =
    withRuntime { implicit runtime =>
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

  def testBlockingOfReturnsError(canBlock: CanBlock[IO]): Result =
    withRuntime { implicit runtime =>
      val expected = new RuntimeException("test error")
      val actual   = canBlock.blockingOf[Int](throwThrowable[Int](expected)).attempt.unsafeRunSync()
      actual ==== Left(expected)
    }

}
