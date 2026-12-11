package effectie.core

import scala.annotation.implicitNotFound

/** `CanBlock[F]` runs a blocking operation on a thread pool for blocking operations,
  * so that it does not block the threads of the compute pool.
  * It works like `IO.blocking` in cats-effect 3.
  *
  * {{{
  * CanBlock[F].blockingOf(Files.readAllLines(path))
  * }}}
  *
  * - cats-effect 3: `IO.blocking` or `Sync[F].blocking`.
  *   On Scala.js, cats-effect 3 runs it like `IO.delay` because Scala.js has only one thread.
  * - cats-effect 2 and Monix 3: `Blocker.delay`. It needs an implicit `Blocker` and an implicit `ContextShift[F]`.
  * - `Future`: `Future(scala.concurrent.blocking(a))` with the implicit `ExecutionContext`.
  * - `cats.Id`: it runs `a` at once on the current thread.
  *
  * @author Kevin Lee
  * @since 2022-12-31
  */
@implicitNotFound(
  """
  Could not find an implicit CanBlock[${F}]. You can probably find it from the effectie.instances package.
  ---
  If you want to use IO from cats-effect 2, try effectie-cats-effect2.
  It also needs an implicit cats.effect.Blocker and an implicit ContextShift[IO].
    import effectie.instances.ce2.canBlock._

    // for Scala 3
    import effectie.instances.ce2.canBlock.given
    // or
    import effectie.instances.ce2.canBlock.ioCanBlock

  For cats-effect 3, try effectie-cats-effect3.
    import effectie.instances.ce3.canBlock._

    // for Scala 3
    import effectie.instances.ce3.canBlock.given
    // or
    import effectie.instances.ce3.canBlock.ioCanBlock

  If you want to use Task from Monix 3, try effectie-monix3.
  It also needs an implicit cats.effect.Blocker and an implicit ContextShift[Task].
    import effectie.instances.monix3.canBlock._

    // for Scala 3
    import effectie.instances.monix3.canBlock.given
    // or
    import effectie.instances.monix3.canBlock.taskCanBlock

  For Scala's Future, It is just
    import effectie.instances.future.canBlock._

    // for Scala 3
    import effectie.instances.future.canBlock.given
    // or
    import effectie.instances.future.canBlock.canBlockFuture

  If you don't want to use any effect but the raw data, you can use the instance for cats.Id
    import effectie.instances.id.canBlock._

    // for Scala 3
    import effectie.instances.id.canBlock.given
    // or
    import effectie.instances.id.canBlock.idCanBlock
  ---
  """
)
trait CanBlock[F[*]] {
  def blockingOf[A](a: => A): F[A]
}
object CanBlock {
  def apply[F[*]: CanBlock]: CanBlock[F] = implicitly[CanBlock[F]]
}
