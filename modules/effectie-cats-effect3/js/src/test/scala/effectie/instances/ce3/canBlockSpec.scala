package effectie.instances.ce3

import cats.effect._
import effectie.core.CanBlock
import munit.Assertions

import java.util.concurrent.atomic.AtomicInteger

/** On JS, cats-effect 3's IO.blocking is the same as IO.delay because JS has only one thread.
  * So these tests check the value, the laziness and the error, but not the thread.
  *
  * @author Kevin Lee
  * @since 2026-12-12
  */
class canBlockSpec extends munit.CatsEffectSuite {

  @SuppressWarnings(Array("org.wartremover.warts.Throw"))
  def throwThrowable[A](throwable: => Throwable): A =
    throw throwable // scalafix:ok DisableSyntax.throw

  private val instances: List[(String, CanBlock[IO])] = List(
    "effectie.instances.ce3.canBlock"   -> canBlock.ioCanBlock,
    "effectie.instances.ce3.f.canBlock" -> f.canBlock.syncCanBlock[IO],
  )

  instances.foreach {
    case (name, canBlock) =>
      test(s"test CanBlock[IO].blockingOf from $name should return the value") {
        canBlock.blockingOf(123).map(actual => Assertions.assertEquals(actual, 123))
      }

      test(s"test CanBlock[IO].blockingOf from $name should not run before the IO runs") {
        val counter       = new AtomicInteger(0)
        val io            = canBlock.blockingOf(counter.incrementAndGet())
        val beforeRunning = counter.get()
        io.map { result =>
          Assertions.assertEquals(beforeRunning, 0)
          Assertions.assertEquals(result, 1)
          Assertions.assertEquals(counter.get(), 1)
        }
      }

      test(s"test CanBlock[IO].blockingOf from $name should return the error from the thunk") {
        val expected = new RuntimeException("test error")
        canBlock
          .blockingOf[Int](throwThrowable[Int](expected))
          .attempt
          .map(actual => Assertions.assertEquals(actual, Left(expected)))
      }
  }

  test("test effectie.syntax.block.blockingOf[IO] should return the value") {
    import effectie.syntax.block._
    import canBlock.ioCanBlock
    blockingOf[IO](123).map(actual => Assertions.assertEquals(actual, 123))
  }

}
