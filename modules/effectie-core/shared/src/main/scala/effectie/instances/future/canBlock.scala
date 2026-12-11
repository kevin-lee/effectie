package effectie.instances.future

import effectie.core.CanBlock

import scala.concurrent.{ExecutionContext, Future, blocking}

/** @author Kevin Lee
  * @since 2023-01-01
  */
object canBlock {

  /** It runs `a` in `scala.concurrent.blocking` with the given `ExecutionContext`.
    * `scala.concurrent.blocking` lets the `ExecutionContext` know that `a` blocks the thread.
    * Then, for example, `ExecutionContext.global` can add a thread while `a` blocks one.
    * An `ExecutionContext` that does not support `BlockContext` (e.g. a fixed thread pool) ignores it.
    */
  implicit def canBlockFuture(implicit EC: ExecutionContext): CanBlock[Future] = new CanBlockFuture

  private final class CanBlockFuture(implicit EC: ExecutionContext) extends CanBlock[Future] {
    @inline override final def blockingOf[A](a: => A): Future[A] = Future(blocking(a))
  }
}
