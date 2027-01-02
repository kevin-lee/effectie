package effectie.instances.ce3

import cats.Id
import cats.effect.IO
import cats.effect.unsafe.IORuntime
import effectie.core.CanBlock
import effectie.testing.TestTimeouts
import hedgehog.*
import hedgehog.runner.*

import java.util.concurrent.Executors
import scala.concurrent.{Await, ExecutionContext, Future}

/** It checks that Scala 3 users can import the CanBlock instances with `given`,
  * as the message of `@implicitNotFound` on `CanBlock` says.
  *
  * @author Kevin Lee
  * @since 2026-12-12
  */
object canBlockGivenSpec extends Properties {
  override def tests: List[Test] = List(
    example("test import effectie.instances.ce3.canBlock.given", testCe3Given),
    example("test import effectie.instances.ce3.f.canBlock.given", testCe3FGiven),
    example("test import effectie.instances.id.canBlock.given", testIdGiven),
    example("test import effectie.instances.future.canBlock.given", testFutureGiven),
  )

  def testCe3Given: Result = {
    import effectie.instances.ce3.canBlock.given
    val runtime = IORuntime.builder().build()
    try CanBlock[IO].blockingOf(123).unsafeRunSync()(using runtime) ==== 123
    finally runtime.shutdown()
  }

  def testCe3FGiven: Result = {
    import effectie.instances.ce3.f.canBlock.given
    val runtime = IORuntime.builder().build()
    try CanBlock[IO].blockingOf(123).unsafeRunSync()(using runtime) ==== 123
    finally runtime.shutdown()
  }

  def testIdGiven: Result = {
    import effectie.instances.id.canBlock.given
    CanBlock[Id].blockingOf(123) ==== 123
  }

  def testFutureGiven: Result = {
    import effectie.instances.future.canBlock.given
    val es = Executors.newFixedThreadPool(1)
    try {
      given ExecutionContext = ExecutionContext.fromExecutorService(es)
      Await.result(CanBlock[Future].blockingOf(123), TestTimeouts.MaxWait) ==== 123
    } finally es.shutdown()
  }

}
