package effectie.testing

import scala.concurrent.duration._

/** The time limit that all specs share.
  *
  * It only stops a test that hangs. A test that passes ends as soon as its `Future` completes,
  * so a long limit does not make it slower, but a short limit makes it fail on a slow machine.
  *
  * @author Kevin Lee
  * @since 2027-01-02
  */
object TestTimeouts {
  val MaxWait: FiniteDuration = 10.seconds
}
