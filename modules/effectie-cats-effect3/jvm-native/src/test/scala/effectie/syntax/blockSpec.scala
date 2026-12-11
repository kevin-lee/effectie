package effectie.syntax

import cats.effect._
import cats.effect.unsafe.IORuntime
import effectie.instances.ce3.canBlock.ioCanBlock
import hedgehog._
import hedgehog.runner._

import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.{Executors, ThreadFactory}
import scala.concurrent.ExecutionContext

/** @author Kevin Lee
  * @since 2026-12-12
  */
object blockSpec extends Properties {
  override def tests: List[Test] = List(
    property("test block.blockingOf[IO] should return the value", testBlockingOfReturnsValue),
    example("test block.blockingOf[IO] should run on the blocking pool", testBlockingOfRunsOnBlockingPool),
    property("test all.blockingOf[IO] should return the value", testAllBlockingOfReturnsValue),
  )

  private val ComputePrefix  = "effectie-test-compute-"
  private val BlockingPrefix = "effectie-test-blocking-"

  private def namedThreadFactory(prefix: String): ThreadFactory = new ThreadFactory {
    private val count = new AtomicInteger(0)

    override def newThread(r: Runnable): Thread = {
      val thread = new Thread(r, prefix + count.incrementAndGet().toString)
      thread.setDaemon(true)
      thread
    }
  }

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

  def testBlockingOfReturnsValue: Property =
    for {
      n <- Gen.int(Range.linear(Int.MinValue, Int.MaxValue)).log("n")
    } yield withRuntime { implicit runtime =>
      import effectie.syntax.block._
      blockingOf[IO](n).unsafeRunSync() ==== n
    }

  def testBlockingOfRunsOnBlockingPool: Result =
    withRuntime { implicit runtime =>
      import effectie.syntax.block._
      val threadName = blockingOf[IO](Thread.currentThread().getName).unsafeRunSync()
      Result
        .assert(threadName.startsWith(BlockingPrefix))
        .log(s"blockingOf should run on the blocking pool, but it ran on $threadName")
    }

  def testAllBlockingOfReturnsValue: Property =
    for {
      n <- Gen.int(Range.linear(Int.MinValue, Int.MaxValue)).log("n")
    } yield withRuntime { implicit runtime =>
      import effectie.syntax.all._
      blockingOf[IO](n).unsafeRunSync() ==== n
    }

}
