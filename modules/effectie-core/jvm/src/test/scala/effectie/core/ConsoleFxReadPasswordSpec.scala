package effectie.core

import effectie.instances.tries.fxCtor._
import hedgehog._
import hedgehog.runner._

import scala.util.{Failure, Success, Try}

/** It is only for JVM, because Scala.js and Scala Native 0.5.11 have no java.io.Console.
  *
  * @author Kevin Lee
  * @since 2027-01-02
  */
object ConsoleFxReadPasswordSpec extends Properties {

  override def tests: List[Test] = List(
    example(
      "test ConsoleFx[Try].readPassword should fail with NoConsoleException when the process has no console",
      testReadPasswordShouldFailWhenNoConsole,
    )
  )

  def testReadPasswordShouldFailWhenNoConsole: Result =
    Option(System.console()) match {
      case None =>
        ConsoleFx[Try].readPassword match {
          case Failure(ex: NoConsoleException) =>
            ex.getMessage ==== "The process has no console. The standard input or the standard output may be redirected."
          case Failure(ex) =>
            Result.failure.log(s"NoConsoleException was expected but the failure was ${ex.toString}")
          case Success(_) =>
            Result.failure.log("NoConsoleException was expected but readPassword succeeded")
        }
      case Some(_) =>
        /* The forked test process normally has no console. If it has one, readPassword would wait for input. */
        Result.success.log("Skipped because the test process has a console")
    }

}
