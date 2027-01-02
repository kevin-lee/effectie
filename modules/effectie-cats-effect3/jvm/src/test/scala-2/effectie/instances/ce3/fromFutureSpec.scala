package effectie.instances.ce3

import cats.effect._
import effectie.core.FromFuture
import effectie.instances.ce3.compat.CatsEffectIoCompatForFuture
import effectie.testing.TestTimeouts
import extras.concurrent.testing.ConcurrentSupport
import extras.concurrent.testing.types.{ErrorLogger, WaitFor}
import fromFuture._
import hedgehog._
import hedgehog.runner._

import scala.concurrent.Future

/** @author Kevin Lee
  * @since 2020-09-22
  */
object fromFutureSpec extends Properties {
  private implicit val errorLogger: ErrorLogger[Throwable] = ErrorLogger.printlnDefaultErrorLogger

  override def tests: List[Test] = List(
    property("test FromFuture[IO].toEffect", testToEffect)
  )

  private val waitFor = WaitFor(TestTimeouts.MaxWait)

  def testToEffect: Property = for {
    a <- Gen.int(Range.linear(Int.MinValue, Int.MaxValue)).log("a")
  } yield {
    val compat = new CatsEffectIoCompatForFuture
    import compat.ec

    testing.IoAppUtils.withNewRuntime { implicit rt =>
      ConcurrentSupport.runAndShutdown(compat.es, waitFor) {
        lazy val fa = Future(a)
        val actual  = FromFuture[IO].toEffect(fa).unsafeRunSync()

        actual ==== a
      }
    }
  }

}
