package effectie.instances.ce2

import cats.effect.{Blocker, ContextShift, IO}
import effectie.core.CanBlock

/** @author Kevin Lee
  * @since 2023-01-01
  */
object canBlock {

  /** It uses `Blocker.delay`. It runs `a` on the `Blocker`'s thread pool,
    * and then it goes back to the thread pool of the `ContextShift[IO]`.
    */
  implicit def ioCanBlock(implicit blocker: Blocker, contextShift: ContextShift[IO]): CanBlock[IO] =
    new CanBlockIo(blocker)

  private final class CanBlockIo(blocker: Blocker)(implicit contextShift: ContextShift[IO]) extends CanBlock[IO] {
    @inline override final def blockingOf[A](a: => A): IO[A] =
      blocker.delay[IO, A](a)
  }
}
