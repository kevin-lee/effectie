package effectie.instances.id

import cats.Id
import effectie.core.CanBlock
import hedgehog._
import hedgehog.runner._

import java.util.concurrent.atomic.AtomicInteger
import scala.util.Try

/** @author Kevin Lee
  * @since 2026-12-12
  */
object canBlockSpec extends Properties {
  override def tests: List[Test] = List(
    property("test CanBlock[Id].blockingOf should return the value", testBlockingOfReturnsValue),
    example("test CanBlock[Id].blockingOf should run the thunk once", testBlockingOfRunsThunkOnce),
    example("test CanBlock[Id].blockingOf should throw the error from the thunk", testBlockingOfThrowsError),
  )

  @SuppressWarnings(Array("org.wartremover.warts.Throw"))
  def throwThrowable[A](throwable: => Throwable): A =
    throw throwable // scalafix:ok DisableSyntax.throw

  def testBlockingOfReturnsValue: Property =
    for {
      n <- Gen.int(Range.linear(Int.MinValue, Int.MaxValue)).log("n")
    } yield {
      import effectie.instances.id.canBlock.idCanBlock
      CanBlock[Id].blockingOf(n) ==== n
    }

  def testBlockingOfRunsThunkOnce: Result = {
    import effectie.instances.id.canBlock.idCanBlock
    val counter = new AtomicInteger(0)
    val result  = CanBlock[Id].blockingOf(counter.incrementAndGet())
    Result.all(
      List(
        result ==== 1,
        counter.get() ==== 1,
      )
    )
  }

  def testBlockingOfThrowsError: Result = {
    import effectie.instances.id.canBlock.idCanBlock
    val expected = new RuntimeException("test error")
    val actual   = Try(CanBlock[Id].blockingOf[Int](throwThrowable[Int](expected)))
    actual.toEither ==== Left(expected)
  }

}
