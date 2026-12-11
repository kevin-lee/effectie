package effectie.syntax

import effectie.core.CanBlock

/** @author Kevin Lee
  * @since 2026-12-12
  */
trait block {
  import effectie.syntax.block.*

  def blockingOf[F[*]]: CurriedBlockingOf[F] = new CurriedBlockingOf[F]

}
object block extends block {

  private[block] final class CurriedBlockingOf[F[*]](
    private val dummy: Boolean = true
  ) extends AnyVal {
    def apply[A](a: => A)(using CB: CanBlock[F]): F[A] =
      CB.blockingOf(a)
  }

}
