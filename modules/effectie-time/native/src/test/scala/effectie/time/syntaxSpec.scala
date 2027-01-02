package effectie.time

import cats.effect.{IO, Ref}
import cats.syntax.all._
import effectie.syntax.all._
import effectie.time.syntax._
import hedgehog._
import hedgehog.runner._

import java.time.Instant
import scala.concurrent.duration._

/** @author Kevin Lee
  * @since 2024-01-08
  */
object syntaxSpec extends Properties {

  import effectie.instances.ce3.fx.ioFx

  import cats.effect.unsafe.implicits.global

  type F[A] = IO[A]
  val F = IO

  override def tests: List[Test] = List(
    property("test FiniteDuration +- FiniteDuration to create ApproxFiniteDuration", testPlusMinus),
    property("test FiniteDuration.isWithIn(ApproxFiniteDuration) with valid FiniteDuration", testIsWithInValid),
    property("test FiniteDuration.isWithIn(ApproxFiniteDuration) with invalid FiniteDuration", testIsWithInInvalid),
    property("test F[A].withTimeSpent", testWithTimeSpent),
  )

  private def runIO(test: F[Result]): Result = test.unsafeRunSync()

  def testPlusMinus: Property =
    for {
      tolerance <- Gen.int(Range.linear(0, Int.MaxValue >> 1)).log("tolerance")
      base      <- Gen.int(Range.linear(tolerance, Int.MaxValue >> 1)).log("base")

      expected <- Gen
                    .constant(
                      ApproxFiniteDuration(base.seconds, tolerance.seconds)
                    )
                    .log("approxFiniteDuration")
    } yield {
      val baseDuration      = base.seconds
      val toleranceDuration = tolerance.seconds

      val actual = baseDuration +- toleranceDuration
      actual ==== expected
    }

  def testIsWithInValid: Property =
    for {
      tolerance <- Gen.int(Range.linear(0, Int.MaxValue >> 1)).log("tolerance")
      base      <- Gen.int(Range.linear(tolerance, Int.MaxValue >> 1)).log("base")

      approx <- Gen
                  .constant(
                    ApproxFiniteDuration(base.seconds, tolerance.seconds)
                  )
                  .log("approxFiniteDuration")
    } yield {
      Result.all(
        List(
          {
            val min = base - tolerance
            Result.diffNamed(show"${min.toString}.seconds.isWithIn($approx) should be true", min.seconds, approx)(
              _.isWithIn(_)
            )
          }, {
            Result.diffNamed(show"${base.toString}.seconds.isWithIn($approx) should be true", base.seconds, approx)(
              _.isWithIn(_)
            )
          }, {
            val max = base + tolerance
            Result.diffNamed(show"${max.toString}.seconds.isWithIn($approx) should be true", max.seconds, approx)(
              _.isWithIn(_)
            )
          },
        )
      )
    }

  def testIsWithInInvalid: Property =
    for {
      tolerance <- Gen.int(Range.linear(0, (Int.MaxValue >> 1) - 3)).log("tolerance")
      base      <- Gen.int(Range.linear(tolerance + 1, (Int.MaxValue >> 1) - 2)).log("base")

      approx <- Gen
                  .constant(
                    ApproxFiniteDuration(base.seconds, tolerance.seconds)
                  )
                  .log("approxFiniteDuration")
    } yield {
      Result.all(
        List(
          {
            val min = base - tolerance - 1
            Result.diffNamed(show"${min.toString}.seconds.isWithIn($approx) should be false", min.seconds, approx)(
              !_.isWithIn(_)
            )
          }, {
            val max = base + tolerance + 2
            Result.diffNamed(show"${max.toString}.seconds.isWithIn($approx) should be false", max.seconds, approx)(
              !_.isWithIn(_)
            )
          },
        )
      )
    }

  /* The test moves the clock forward, so a slow machine cannot change the result. */
  private def controlledTimeSource(clock: Ref[F, Long]): TimeSource[F] =
    TimeSource.withSources[F]("Test", pureOf(Instant.EPOCH), clock.get)

  def testWithTimeSpent: Property =
    for {
      startNanos   <- Gen.long(Range.linear(0L, 1000000000000L)).log("startNanos")
      elapsedNanos <- Gen.long(Range.linear(1L, 1000000000000L)).log("elapsedNanos")
    } yield runIO {
      for {
        clock              <- Ref.of[F, Long](startNanos)
        resultAndTimeSpent <- {
                                clock.update(_ + elapsedNanos) *>
                                  pureOf("Done")
                              }.withTimeSpent(controlledTimeSource(clock))
        (result, timeSpent) = resultAndTimeSpent
      } yield Result.all(
        List(
          result ==== "Done",
          timeSpent ==== TimeSource.TimeSpent(elapsedNanos.nanoseconds),
        )
      )
    }

}
