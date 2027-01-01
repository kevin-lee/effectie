package effectie.core

import effectie.instances.tries.fxCtor._
import hedgehog._
import hedgehog.runner._

import java.io.{ByteArrayOutputStream, EOFException, Reader}
import scala.util.{Failure, Success, Try}

/** @author Kevin Lee
  * @since 2027-01-02
  */
object ConsoleFxSpec extends Properties {

  override def tests: List[Test] = List(
    property(
      "test ConsoleFx[Try].readYesNo should return the answer and ask again after each wrong answer",
      testReadYesNoShouldReturnAnswer,
    ),
    property(
      "test ConsoleFx[Try].readYesNo should return the answer when the last line has no line separator",
      testReadYesNoShouldReturnAnswerWithoutLineSeparator,
    ),
    property(
      "test ConsoleFx[Try].readYesNo should ask only once and fail with EOFException when the input is closed",
      testReadYesNoShouldFailWhenInputIsClosed,
    ),
    property(
      "test ConsoleFx[Try].readYesNo should fail with EOFException when the input ends after wrong answers",
      testReadYesNoShouldFailWhenInputEndsAfterWrongAnswers,
    ),
    property(
      "test ConsoleFx[Try].readYesNo should fail with EOFException when the input ends in a wrong answer without a line separator",
      testReadYesNoShouldFailWhenInputEndsInWrongAnswer,
    ),
  )

  def testReadYesNoShouldReturnAnswer: Property =
    for {
      prompt            <- genPrompt.log("prompt")
      wrongAnswers      <- genWrongAnswers.log("wrongAnswers")
      answerAndExpected <- genAnswerAndExpected.log("answerAndExpected")
    } yield {
      val (answer, expected) = answerAndExpected
      val (actual, output)   = runReadYesNo(prompt, toLines(wrongAnswers :+ answer))
      Result.all(
        List(
          actual ==== Success(expected),
          output ==== expectedOutput(prompt, wrongAnswers.length + 1),
        )
      )
    }

  def testReadYesNoShouldReturnAnswerWithoutLineSeparator: Property =
    for {
      prompt            <- genPrompt.log("prompt")
      wrongAnswers      <- genWrongAnswers.log("wrongAnswers")
      answerAndExpected <- genAnswerAndExpected.log("answerAndExpected")
    } yield {
      val (answer, expected) = answerAndExpected
      val (actual, output)   = runReadYesNo(prompt, toLines(wrongAnswers) + answer)
      Result.all(
        List(
          actual ==== Success(expected),
          output ==== expectedOutput(prompt, wrongAnswers.length + 1),
        )
      )
    }

  def testReadYesNoShouldFailWhenInputIsClosed: Property =
    for {
      prompt <- genPrompt.log("prompt")
    } yield {
      val (actual, output) = runReadYesNo(prompt, "")
      Result.all(
        List(
          assertEndOfInput(actual),
          output ==== expectedOutput(prompt, 1),
        )
      )
    }

  def testReadYesNoShouldFailWhenInputEndsAfterWrongAnswers: Property =
    for {
      prompt       <- genPrompt.log("prompt")
      wrongAnswers <- genWrongAnswers.log("wrongAnswers")
    } yield {
      val (actual, output) = runReadYesNo(prompt, toLines(wrongAnswers))
      Result.all(
        List(
          assertEndOfInput(actual),
          output ==== expectedOutput(prompt, wrongAnswers.length + 1),
        )
      )
    }

  def testReadYesNoShouldFailWhenInputEndsInWrongAnswer: Property =
    for {
      prompt          <- genPrompt.log("prompt")
      wrongAnswers    <- genWrongAnswers.log("wrongAnswers")
      lastWrongAnswer <- genWrongAnswer.map(_ + "?").log("lastWrongAnswer")
    } yield {
      val (actual, output) = runReadYesNo(prompt, toLines(wrongAnswers) + lastWrongAnswer)
      Result.all(
        List(
          assertEndOfInput(actual),
          output ==== expectedOutput(prompt, wrongAnswers.length + 2),
        )
      )
    }

  private def assertEndOfInput(actual: Try[YesNo]): Result =
    actual match {
      case Failure(ex: EOFException) =>
        ex.getMessage ==== "Console has reached end of input"
      case Failure(ex) =>
        Result.failure.log(s"EOFException was expected but the failure was ${ex.toString}")
      case Success(answer) =>
        Result.failure.log(s"EOFException was expected but the answer was ${answer.toString}")
    }

  private def genPrompt: Gen[String] = Gen.string(Gen.alphaNum, Range.linear(1, 20))

  /* An empty line is also a wrong answer. */
  private def genWrongAnswer: Gen[String] =
    Gen.string(Gen.alphaNum, Range.linear(0, 5)).map {
      case "y" | "Y" | "n" | "N" => ""
      case answer => answer
    }

  private def genWrongAnswers: Gen[List[String]] = genWrongAnswer.list(Range.linear(0, 5))

  private def genAnswerAndExpected: Gen[(String, YesNo)] =
    Gen.element1(
      ("y", YesNo.yes),
      ("Y", YesNo.yes),
      ("n", YesNo.no),
      ("N", YesNo.no),
    )

  private def toLines(lines: List[String]): String = lines.map(_ + "\n").mkString

  private def expectedOutput(prompt: String, times: Int): String =
    List.fill(times)(prompt + System.lineSeparator()).mkString

  private def runReadYesNo(prompt: String, input: String): (Try[YesNo], String) = {
    val out    = new ByteArrayOutputStream()
    val actual = Console.withOut(out) {
      Console.withIn(new EndingReader(input)) {
        ConsoleFx[Try].readYesNo(prompt)
      }
    }
    (actual, out.toString("UTF-8"))
  }

  /* It reports the end of the input only twice, and then it fails with NoSuchElementException.
   * So a test fails instead of running forever when the code keeps reading after the end of the input.
   * It needs two, because the first one ends the last line when the line has no line separator.
   */
  private final class EndingReader(input: String) extends Reader {

    private val chars: Iterator[Int] = input.iterator.map(_.toInt) ++ Iterator.fill(2)(-1)

    override def read(buffer: Array[Char], offset: Int, length: Int): Int = {
      val char = chars.next()
      if (char < 0) {
        -1
      } else {
        buffer.update(offset, char.toChar)
        1
      }
    }

    override def close(): Unit = ()
  }

}
