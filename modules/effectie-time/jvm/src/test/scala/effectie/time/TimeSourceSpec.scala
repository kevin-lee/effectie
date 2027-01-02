package effectie.time

import cats.effect._
import cats.effect.concurrent.Ref
import cats.syntax.all._
import effectie.syntax.all._
import effectie.time.syntax._
import hedgehog._
import hedgehog.runner._

import java.time.Instant
import scala.concurrent.duration._

object TimeSourceSpec extends Properties {
  import effectie.instances.ce2.fx.ioFx

  type F[A] = IO[A]
  val F = IO

  implicit val timer: Timer[F] = F.timer(scala.concurrent.ExecutionContext.global)

  override def tests: List[Test] = List(
    example("test Show[TimeSource]", testShowTimeSource),
    example("example test TimeSource[F].realTime and TimeSource[F].monotonic", testRealTimeAndMonotonicExample),
    property("property test TimeSource[F].realTime and TimeSource[F].monotonic", testRealTimeAndMonotonicProperty),
    example("test default TimeSource - realTime", testDefaultTimeSourceRealTime),
    example("test default TimeSource - monotonic", testDefaultTimeSourceMonotonic),
    property("test TimeSource[F].timeSpent", testTimeSpent),
    example("test default TimeSource - timeSpent", testDefaultTimeSourceTimeSpent),
  )

  private def runIO(test: F[Result]): Result = test.unsafeRunSync()

  def testShowTimeSource: Result = {
    val name     = "test TimeSource"
    val expected = s"DefaultTimeSource(name=$name)"
    val actual   = TimeSource.default[F](name).show
    actual ==== expected
  }

  def testRealTimeAndMonotonicExample: Result = runIO {
    val epochSeconds = 123456789L
    val nanoSeconds  = 123456789L
    val fullNanos    = epochSeconds * 1000000000L + nanoSeconds

    val expectedMillis = fullNanos / 1000000L
    val expectedNanos  = fullNanos

    implicit val sourcedTimeSource: TimeSource[F] = TimeSource.withSources[F](
      "Test",
      pureOf(Instant.ofEpochSecond(epochSeconds, nanoSeconds)),
      pureOf(fullNanos),
    )

    val timeSource = TimeSource[F]

    import scala.concurrent.duration._
    List(
      timeSource
        .realTime
        .map(time => (time ==== expectedMillis.milliseconds).log("timeSource.realTime")),
      timeSource
        .realTimeTo(MILLISECONDS)
        .map(time => (time ==== expectedMillis.milliseconds).log("timeSource.realTimeTo(MILLISECONDS)")),
      timeSource
        .realTimeTo(NANOSECONDS)
        .map(time => (time ==== expectedNanos.nanoseconds).log("timeSource.realTimeTo(NANOSECONDS)")),
      timeSource
        .monotonic
        .map(time => (time ==== expectedNanos.nanoseconds).log("timeSource.monotonic")),
      timeSource
        .monotonicTo(MILLISECONDS)
        .map(time => (time ==== expectedMillis.milliseconds).log("timeSource.monotonicTo(MILLISECONDS)")),
      timeSource
        .monotonicTo(NANOSECONDS)
        .map(time => (time ==== expectedNanos.nanoseconds).log("timeSource.monotonicTo(NANOSECONDS)")),
    ).sequence
      .map(Result.all)
  }

  def testRealTimeAndMonotonicProperty: Property = {
    for {
      epochSeconds <- Gen.long(Range.linear(1L, 999999999L)).log("epochSeconds")
      nanoSeconds  <- Gen.long(Range.linear(1L, 999999999L)).log("nanoSeconds")
      fullNanos    <- Gen.constant(epochSeconds * 1000000000L + nanoSeconds).log("fullNanos")

    } yield runIO {
      val expectedMillis = fullNanos / 1000000L
      val expectedNanos  = fullNanos

      val timeSource = TimeSource.withSources[F](
        "Test",
        pureOf(Instant.ofEpochSecond(epochSeconds, nanoSeconds)),
        pureOf(fullNanos),
      )

      import scala.concurrent.duration._
      List(
        timeSource
          .realTime
          .map(time => (time ==== expectedMillis.milliseconds).log("timeSource.realTime")),
        timeSource
          .realTimeTo(MILLISECONDS)
          .map(time => (time ==== expectedMillis.milliseconds).log("timeSource.realTimeTo(MILLISECONDS)")),
        timeSource
          .realTimeTo(NANOSECONDS)
          .map(time => (time ==== expectedNanos.nanoseconds).log("timeSource.realTimeTo(NANOSECONDS)")),
        timeSource
          .monotonic
          .map(time => (time ==== expectedNanos.nanoseconds).log("timeSource.monotonic")),
        timeSource
          .monotonicTo(MILLISECONDS)
          .map(time => (time ==== expectedMillis.milliseconds).log("timeSource.monotonicTo(MILLISECONDS)")),
        timeSource
          .monotonicTo(NANOSECONDS)
          .map(time => (time ==== expectedNanos.nanoseconds).log("timeSource.monotonicTo(NANOSECONDS)")),
      ).sequence
        .map(Result.all)
    }
  }

  def testDefaultTimeSourceRealTime: Result = runIO {

    val now            = Instant.now()
    val expectedNanos  = now.getEpochSecond * 1000000000L + now.getNano
    val expectedMillis = expectedNanos / 1000000L

    val timeSource = TimeSource.default[F](
      "Test"
    )

    List(
      timeSource
        .realTime
        .map(time =>
          Result
            .diff(time, (expectedMillis.milliseconds +- 1000.milliseconds))(_.isWithIn(_))
            .log("timeSource.realTime"),
        ),
      timeSource
        .realTimeTo(MILLISECONDS)
        .map(time =>
          Result
            .diff(time, (expectedMillis.milliseconds +- 1000.milliseconds))(_.isWithIn(_))
            .log("timeSource.realTimeTo(MILLISECONDS)"),
        ),
      timeSource
        .realTimeTo(NANOSECONDS)
        .map(time =>
          Result
            .diff(time, (expectedNanos.nanoseconds +- 1000.milliseconds))(_.isWithIn(_))
            .log("timeSource.realTimeTo(NANOSECONDS)"),
        ),
    ).sequence
      .map(Result.all)
  }

  def testDefaultTimeSourceMonotonic: Result = runIO {

    val expectedNanos  = System.nanoTime()
    val expectedMillis = expectedNanos / 1000000L

    val timeSource = TimeSource.default[F](
      "Test"
    )

    List(
      timeSource
        .monotonic
        .map(time =>
          Result
            .diff(time, (expectedNanos.nanoseconds +- 1000.milliseconds))(_.isWithIn(_))
            .log("timeSource.monotonic"),
        ),
      timeSource
        .monotonicTo(MILLISECONDS)
        .map(time =>
          Result
            .diff(time, (expectedMillis.milliseconds +- 1000.milliseconds))(_.isWithIn(_))
            .log("timeSource.monotonicTo(MILLISECONDS)"),
        ),
      timeSource
        .monotonicTo(NANOSECONDS)
        .map(time =>
          Result
            .diff(time, (expectedNanos.nanoseconds +- 1000.milliseconds))(_.isWithIn(_))
            .log("timeSource.monotonicTo(NANOSECONDS)"),
        ),
    ).sequence
      .map(Result.all)
  }

  /* The test moves the clock forward, so a slow machine cannot change the result. */
  private def controlledTimeSource(clock: Ref[F, Long]): TimeSource[F] =
    TimeSource.withSources[F]("Test", pureOf(Instant.EPOCH), clock.get)

  def testTimeSpent: Property =
    for {
      startNanos   <- Gen.long(Range.linear(0L, 1000000000000L)).log("startNanos")
      elapsedNanos <- Gen.long(Range.linear(1L, 1000000000000L)).log("elapsedNanos")
    } yield runIO {
      for {
        clock              <- Ref.of[F, Long](startNanos)
        resultAndTimeSpent <- controlledTimeSource(clock).timeSpent {
                                clock.update(_ + elapsedNanos) *>
                                  pureOf("Done")
                              }
        (result, timeSpent) = resultAndTimeSpent
      } yield Result.all(
        List(
          result ==== "Done",
          timeSpent ==== TimeSource.TimeSpent(elapsedNanos.nanoseconds),
        )
      )
    }

  /* This test uses the real clock. It has no upper limit, because a slow machine can make the measured time longer.
   * The tolerance is for timers that fire early. For example, a Node.js timer can fire up to 1 millisecond early.
   */
  def testDefaultTimeSourceTimeSpent: Result = runIO {
    val waitFor   = 200.milliseconds
    val tolerance = 10.milliseconds

    for {
      resultAndTimeSpent <- TimeSource.default[F]("Test").timeSpent {
                              F.sleep(waitFor) *>
                                pureOf("Done")
                            }
      (result, timeSpent) = resultAndTimeSpent
    } yield Result.all(
      List(
        result ==== "Done",
        Result.diffNamed(
          show"timeSpent should not be shorter than $waitFor (tolerance: $tolerance)",
          timeSpent.timeSpent,
          waitFor - tolerance,
        )(_ >= _),
      )
    )
  }

}
