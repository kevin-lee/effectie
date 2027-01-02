package effectie.instances.future

import effectie.core.CanBlock
import effectie.testing.TestTimeouts
import hedgehog._
import hedgehog.runner._

import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.{ExecutorService, Executors}
import scala.concurrent.{Await, BlockContext, CanAwait, ExecutionContext, Future}
import scala.util.Try

/** @author Kevin Lee
  * @since 2023-01-01
  */
object canBlockSpec extends Properties {
  override def tests: List[Test] = List(
    property("test CanBlock[Future].blockingOf should return the value", testBlockingOfReturnsValue),
    example(
      "test CanBlock[Future].blockingOf should run the thunk in scala.concurrent.blocking",
      testBlockingOfUsesBlocking,
    ),
    example(
      "test FxCtor[Future].effectOf should not run the thunk in scala.concurrent.blocking",
      testEffectOfDoesNotUseBlocking,
    ),
    example("test CanBlock[Future].blockingOf should return the error from the thunk", testBlockingOfReturnsError),
  )

  private val WaitFor = TestTimeouts.MaxWait

  @SuppressWarnings(Array("org.wartremover.warts.Throw"))
  def throwThrowable[A](throwable: => Throwable): A =
    throw throwable // scalafix:ok DisableSyntax.throw

  /** A BlockContext that counts the calls of scala.concurrent.blocking.
    */
  final class CountingBlockContext extends BlockContext {
    val count: AtomicInteger = new AtomicInteger(0)

    override def blockOn[T](thunk: => T)(implicit permission: CanAwait): T = {
      count.incrementAndGet()
      thunk
    }
  }

  /** The ExecutionContext runs each task with the given BlockContext,
    * so scala.concurrent.blocking in the task calls blockContext.blockOn.
    */
  private def withExecutionContext[A](blockContext: BlockContext)(test: ExecutionContext => A): A = {
    val es: ExecutorService = Executors.newFixedThreadPool(1)
    try {
      val ec = new ExecutionContext {
        override def execute(runnable: Runnable): Unit =
          es.execute(new Runnable {
            override def run(): Unit = BlockContext.withBlockContext(blockContext)(runnable.run())
          })

        override def reportFailure(cause: Throwable): Unit = cause.printStackTrace()
      }
      test(ec)
    } finally {
      es.shutdown()
    }
  }

  def testBlockingOfReturnsValue: Property =
    for {
      n <- Gen.int(Range.linear(Int.MinValue, Int.MaxValue)).log("n")
    } yield withExecutionContext(new CountingBlockContext) { implicit ec =>
      Await.result(canBlock.canBlockFuture.blockingOf(n), WaitFor) ==== n
    }

  def testBlockingOfUsesBlocking: Result = {
    val blockContext = new CountingBlockContext
    withExecutionContext(blockContext) { implicit ec =>
      val result = Await.result(CanBlock[Future](canBlock.canBlockFuture).blockingOf(123), WaitFor)
      Result.all(
        List(
          result ==== 123,
          (blockContext.count.get() ==== 1).log("blockingOf should call scala.concurrent.blocking once"),
        )
      )
    }
  }

  def testEffectOfDoesNotUseBlocking: Result = {
    val blockContext = new CountingBlockContext
    withExecutionContext(blockContext) { implicit ec =>
      val result = Await.result(fxCtor.fxCtorFuture.effectOf(123), WaitFor)
      Result.all(
        List(
          result ==== 123,
          (blockContext.count.get() ==== 0).log("FxCtor[Future].effectOf should not call scala.concurrent.blocking"),
        )
      )
    }
  }

  def testBlockingOfReturnsError: Result =
    withExecutionContext(new CountingBlockContext) { implicit ec =>
      val expected = new RuntimeException("test error")
      val actual   = Try(Await.result(canBlock.canBlockFuture.blockingOf[Int](throwThrowable[Int](expected)), WaitFor))
      actual.toEither ==== Left(expected)
    }
}
