package effectie.instances.monix3

import cats.effect.{Blocker, ContextShift}
import effectie.core.CanBlock
import monix.eval.Task

/** @author Kevin Lee
  * @since 2023-01-01
  */
object canBlock {

  /** It uses `Blocker.delay` from cats-effect 2. It runs `a` on the `Blocker`'s thread pool,
    * and then it goes back to the default `Scheduler`.
    * (`ContextShift[Task].evalOn` uses `Task.executeOn`.)
    */
  implicit def taskCanBlock(implicit blocker: Blocker, contextShift: ContextShift[Task]): CanBlock[Task] =
    new CanBlockTask(blocker)

  private final class CanBlockTask(blocker: Blocker)(implicit contextShift: ContextShift[Task]) extends CanBlock[Task] {
    @inline override final def blockingOf[A](a: => A): Task[A] =
      blocker.delay[Task, A](a)
  }

}
