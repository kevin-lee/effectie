package effectie.instances.id

import cats.Id
import effectie.core.CanBlock

/** @author Kevin Lee
  * @since 2023-01-01
  */
object canBlock {

  /** `Id` has no thread pool, so it runs `a` at once on the current thread.
    */
  implicit object idCanBlock extends CanBlock[Id] {
    @inline override final def blockingOf[A](a: => A): Id[A] = a
  }
}
