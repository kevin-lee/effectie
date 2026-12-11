package effectie.instances.ce2.f

import cats.effect.{Blocker, ContextShift, Sync}
import effectie.core.CanBlock

/** @author Kevin Lee
  * @since 2026-12-12
  */
object canBlock {

  /** It uses `Blocker.delay`. It runs `a` on the `Blocker`'s thread pool,
    * and then it goes back to the thread pool of the `ContextShift[F]`.
    */
  implicit def syncCanBlock[F[*]](
    implicit F: Sync[F],
    contextShift: ContextShift[F],
    blocker: Blocker,
  ): CanBlock[F] =
    new CanBlock[F] {
      @inline override final def blockingOf[A](a: => A): F[A] =
        blocker.delay[F, A](a)
    }
}
