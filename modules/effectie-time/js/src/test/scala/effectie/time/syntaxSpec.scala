package effectie.time

import cats.effect.IO
import cats.effect.concurrent.Ref
import cats.syntax.all._
import effectie.syntax.all._
import effectie.testing.{FutureTools, RandomGens, TestTimeouts}
import effectie.time.syntax._
import munit.Assertions

import java.time.Instant
import scala.concurrent._
import scala.concurrent.duration._

/** @author Kevin Lee
  * @since 2024-01-08
  */
class syntaxSpec extends munit.FunSuite with FutureTools {

  implicit val ec: ExecutionContext = globalExecutionContext

  override val munitTimeout: FiniteDuration = TestTimeouts.MaxWait

  import effectie.instances.ce2.fx.ioFx

  type F[A] = IO[A]
  val F = IO

  test("test FiniteDuration +- FiniteDuration to create ApproxFiniteDuration") {
    val tolerance = RandomGens.genRandomIntWithMinMax(0, Int.MaxValue >> 1)
    val base      = RandomGens.genRandomIntWithMinMax(tolerance, Int.MaxValue >> 1)

    val expected          = ApproxFiniteDuration(base.seconds, tolerance.seconds)
    val baseDuration      = base.seconds
    val toleranceDuration = tolerance.seconds

    val actual = baseDuration +- toleranceDuration
    Assertions.assertEquals(actual, expected)
  }

  test("test FiniteDuration.isWithIn(ApproxFiniteDuration) with valid FiniteDuration") {
    val tolerance = RandomGens.genRandomIntWithMinMax(0, Int.MaxValue >> 1)
    val base      = RandomGens.genRandomIntWithMinMax(tolerance, Int.MaxValue >> 1)

    val approx = ApproxFiniteDuration(base.seconds, tolerance.seconds)

    {
      val min = base - tolerance
      Assertions.assert(min.seconds.isWithIn(approx), show"${min.toString}.seconds.isWithIn($approx) should be true")
    }
    {
      Assertions.assert(base.seconds.isWithIn(approx), show"${base.toString}.seconds.isWithIn($approx) should be true")
    }
    {
      val max = base + tolerance
      Assertions.assert(max.seconds.isWithIn(approx), show"${max.toString}.seconds.isWithIn($approx) should be true")
    }
  }

  test("test FiniteDuration.isWithIn(ApproxFiniteDuration) with invalid FiniteDuration") {
    val tolerance = RandomGens.genRandomIntWithMinMax(0, (Int.MaxValue >> 1) - 3)
    val base      = RandomGens.genRandomIntWithMinMax(tolerance + 1, (Int.MaxValue >> 1) - 2)

    val approx = ApproxFiniteDuration(base.seconds, tolerance.seconds)

    {
      val min = base - tolerance - 1
      Assertions.assert(
        !min.seconds.isWithIn(approx),
        show"${min.toString}.seconds.isWithIn($approx) should be false",
      )
    }
    {
      val max = base + tolerance + 2
      Assertions.assert(
        !max.seconds.isWithIn(approx),
        show"${max.toString}.seconds.isWithIn($approx) should be false",
      )
    }
  }

  /* The test moves the clock forward, so a slow machine cannot change the result. */
  private def controlledTimeSource(clock: Ref[F, Long]): TimeSource[F] =
    TimeSource.withSources[F]("Test", pureOf(Instant.EPOCH), clock.get)

  test("test F[A].withTimeSpent") {
    val startNanos   = RandomGens.genRandomIntWithMinMax(0, Int.MaxValue).toLong
    val elapsedNanos = RandomGens.genRandomIntWithMinMax(1, Int.MaxValue).toLong

    (for {
      clock              <- Ref.of[F, Long](startNanos)
      resultAndTimeSpent <- {
                              clock.update(_ + elapsedNanos) *>
                                pureOf("Done")
                            }.withTimeSpent(controlledTimeSource(clock))
      (result, timeSpent) = resultAndTimeSpent
    } yield {
      Assertions.assertEquals(result, "Done")
      Assertions.assertEquals(timeSpent.timeSpent, elapsedNanos.nanoseconds)
    }).unsafeToFuture()
  }

}
