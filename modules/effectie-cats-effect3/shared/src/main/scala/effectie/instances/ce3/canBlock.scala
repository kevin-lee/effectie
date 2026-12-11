package effectie.instances.ce3

import cats.effect.IO
import effectie.core.CanBlock

/** @author Kevin Lee
  * @since 2023-01-01
  */
object canBlock {

  /** It uses `IO.blocking`. On Scala.js, `IO.blocking` is the same as `IO.delay` because Scala.js has only one thread.
    */
  implicit object ioCanBlock extends CanBlock[IO] {
    @inline override final def blockingOf[A](a: => A): IO[A] = IO.blocking(a)
  }
}
