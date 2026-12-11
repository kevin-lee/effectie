package effectie.instances.ce3.f

import cats.effect.Sync
import effectie.core.CanBlock

/** @author Kevin Lee
  * @since 2026-12-12
  */
object canBlock {

  /** It uses `Sync[F].blocking`. On Scala.js, it is the same as `Sync[F].delay` because Scala.js has only one thread.
    */
  implicit def syncCanBlock[F[*]: Sync]: CanBlock[F] = new CanBlock[F] {
    @inline override final def blockingOf[A](a: => A): F[A] = Sync[F].blocking(a)
  }
}
