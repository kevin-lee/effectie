package effectie.instances.ce3

import cats.effect.{Clock, IO, Ref}
import cats.{Applicative, Monad}
import effectie.time.syntax._
import hedgehog._
import hedgehog.runner._

import java.time.Instant

//import extras.hedgehog.ce3.syntax.runner._

//import java.time.Instant
import scala.concurrent.duration._

/** @author Kevin Lee
  * @since 2024-01-09
  */
object ClockBasedTimeSourceSpec extends Properties with ClockBased {

  type F[A] = IO[A]
  val F = IO

  override def tests: List[Test] = List(
    example("ClockBasedTimeSource[F].currentTime", testCurrentTime),
    example("ClockBasedTimeSource[F].realTime should return the current time", testRealTime),
    example(
      "ClockBasedTimeSource[F].realTimeTo(MILLISECONDS) should return the current time in milliseconds",
      testRealTimeMilliseconds,
    ),
    example(
      "ClockBasedTimeSource[F].realTimeTo(NANOSECONDS) should return the current time in nanoseconds",
      testRealTimeNanoseconds,
    ),
    example("ClockBasedTimeSource[F].monotonic should return the System.nanoTime() in nanoseconds", testMonotonic),
    example(
      "ClockBasedTimeSource[F].monotonicTo(MILLISECONDS) should return the System.nanoTime() in milliseconds",
      testMonotonicMilliseconds,
    ),
    example(
      "ClockBasedTimeSource[F].monotonicTo(NANOSECONDS) should return the System.nanoTime() in nanoseconds",
      testMonotonicNanoseconds,
    ),
    property("ClockBasedTimeSource[F].timeSpent should return the time spent", testTimeSpent),
  )

  import cats.effect.unsafe.implicits.global

  def testCurrentTime: Result = {
    ClockBasedTimeSource[F]
      .currentTime()
      .flatMap(actual =>
        Clock[F]
          .realTimeInstant
          .map { expected =>
            Result.diff(
              actual.toEpochMilli.milliseconds,
              (expected.toEpochMilli.milliseconds +- 700.milliseconds),
            )(
              _.isWithIn(_)
            )
          }
      )
      .unsafeRunSync()

  }

  def testRealTime: Result = {

    val now            = Instant.now()
    val expectedNanos  = now.getEpochSecond * 1000000000L + now.getNano
    val expectedMillis = expectedNanos / 1000000L
//    val expectedMillis = 0L

    val timeSource = ClockBasedTimeSource[F]

    timeSource
      .realTime
      .map(time =>
        Result
          .diff(time, (expectedMillis.milliseconds +- 1000.milliseconds))(_.isWithIn(_))
          .log("timeSource.realTime"),
      )
      .unsafeRunSync()
  }

  def testRealTimeMilliseconds: Result = {

    val now            = Instant.now()
    val expectedNanos  = now.getEpochSecond * 1000000000L + now.getNano
    val expectedMillis = expectedNanos / 1000000L
//    val expectedMillis = 0L

    val timeSource = ClockBasedTimeSource[F]

    timeSource
      .realTimeTo(MILLISECONDS)
      .map(time =>
        Result
          .diff(time, (expectedMillis.milliseconds +- 1000.milliseconds))(_.isWithIn(_))
          .log("timeSource.realTimeTo(MILLISECONDS)"),
      )
      .unsafeRunSync()
  }

  def testRealTimeNanoseconds: Result = {

    val now           = Instant.now()
    val expectedNanos = now.getEpochSecond * 1000000000L + now.getNano
//    val expectedNanos  = 0L

    val timeSource = ClockBasedTimeSource[F]

    timeSource
      .realTimeTo(NANOSECONDS)
      .map(time =>
        Result
          .diff(time, (expectedNanos.nanoseconds +- 1000.milliseconds))(_.isWithIn(_))
          .log("timeSource.realTimeTo(NANOSECONDS)"),
      )
      .unsafeRunSync()
  }

  def testMonotonic: Result = {

    val expectedNanos = System.nanoTime()
//    val expectedNanos  = 0L

    val timeSource = ClockBasedTimeSource[F]

    timeSource
      .monotonic
      .map(time =>
        Result
          .diff(time, (expectedNanos.nanoseconds +- 1000.milliseconds))(_.isWithIn(_))
          .log("timeSource.monotonic"),
      )
      .unsafeRunSync()

  }

  def testMonotonicMilliseconds: Result = {

    val expectedNanos  = System.nanoTime()
    val expectedMillis = expectedNanos / 1000000L
//    val expectedMillis = 0L

    val timeSource = ClockBasedTimeSource[F]

    timeSource
      .monotonicTo(MILLISECONDS)
      .map(time =>
        Result
          .diff(time, (expectedMillis.milliseconds +- 1000.milliseconds))(_.isWithIn(_))
          .log("timeSource.monotonicTo(MILLISECONDS)"),
      )
      .unsafeRunSync()
  }

  def testMonotonicNanoseconds: Result = {

    val expectedNanos = System.nanoTime()
//    val expectedNanos  = 0L

    val timeSource = ClockBasedTimeSource[F]

    timeSource
      .monotonicTo(NANOSECONDS)
      .map(time =>
        Result
          .diff(time, (expectedNanos.nanoseconds +- 1000.milliseconds))(_.isWithIn(_))
          .log("timeSource.monotonicTo(NANOSECONDS)"),
      )
      .unsafeRunSync()

  }

  /* The test moves this clock forward, so a slow machine cannot change the result. */
  private def controlledClock(nanos: Ref[F, Long]): Clock[F] = new Clock[F] {
    override def applicative: Applicative[F] = Applicative[F]

    override def realTime: F[FiniteDuration] = F.pure(Duration.Zero)

    override def monotonic: F[FiniteDuration] = nanos.get.map(_.nanoseconds)
  }

  private def controlledTimeSource(nanos: Ref[F, Long]): ClockBasedTimeSource[F] =
    ClockBasedTimeSource[F](controlledClock(nanos), Monad[F])

  def testTimeSpent: Property =
    for {
      startNanos   <- Gen.long(Range.linear(0L, 1000000000000L)).log("startNanos")
      elapsedNanos <- Gen.long(Range.linear(1L, 1000000000000L)).log("elapsedNanos")
    } yield {
      (for {
        nanos              <- Ref.of[F, Long](startNanos)
        resultAndTimeSpent <- controlledTimeSource(nanos).timeSpent {
                                nanos.update(_ + elapsedNanos) *>
                                  F.pure("Done")
                              }
        (result, timeSpent) = resultAndTimeSpent
      } yield Result.all(
        List(
          result ==== "Done",
          timeSpent.timeSpent ==== elapsedNanos.nanoseconds,
        )
      )).unsafeRunSync()
    }

}
