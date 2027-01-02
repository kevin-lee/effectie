package effectie.instances.monix3.f

import effectie.core.FromFuture
import effectie.instances.monix3.compat.CatsEffectIoCompatForFuture
import effectie.instances.ce2.f.fromFuture.fromFutureToAsync
import effectie.testing.{FutureTools, RandomGens, TestTimeouts}
import munit.Assertions

import scala.concurrent.duration._
import scala.concurrent.{ExecutionContext, Future}

import monix.eval.Task

/** @author Kevin Lee
  * @since 2020-09-22
  */
class fromFutureSpec extends munit.FunSuite with FutureTools {

  implicit val ec: ExecutionContext = globalExecutionContext

  import monix.execution.Scheduler.Implicits.global

  override val munitTimeout: FiniteDuration = TestTimeouts.MaxWait

  test("test FromFuture[Task].toEffect") {
    val a = RandomGens.genRandomIntWithMinMax(Int.MinValue, Int.MaxValue)

    val compat = new CatsEffectIoCompatForFuture
    import compat.cs

    val expected = a

    lazy val fa = Future(a)
    FromFuture[Task]
      .toEffect(fa)
      .map { actual =>
        Assertions.assertEquals(actual, expected)
      }
      .runToFuture

  }

}
