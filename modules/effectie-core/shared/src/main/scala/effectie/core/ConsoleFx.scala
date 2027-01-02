package effectie.core

import java.io.EOFException

trait ConsoleFx[F[*]] {
  def readLn(implicit fxCtor: FxCtor[F]): F[String]

  /** Reads a password from the console without showing it.
    *
    * If the process has no console, for example when the standard input or the standard output is redirected,
    * the returned `F` fails with [[NoConsoleException]].
    */
  def readPassword(implicit fxCtor: FxCtor[F]): F[Array[Char]]

  def putStr(value: String)(implicit fxCtor: FxCtor[F]): F[Unit]

  def putStrLn(value: String)(implicit fxCtor: FxCtor[F]): F[Unit]

  def putErrStr(value: String)(implicit fxCtor: FxCtor[F]): F[Unit]

  def putErrStrLn(value: String)(implicit fxCtor: FxCtor[F]): F[Unit]

  /** Prints the prompt and reads a line until the line is `y`, `Y`, `n` or `N`.
    *
    * If the input ends before that, for example when the standard input is closed,
    * the returned `F` fails with `java.io.EOFException`.
    */
  def readYesNo(prompt: String)(implicit fxCtor: FxCtor[F]): F[YesNo]
}

object ConsoleFx {
  def apply[F[*]]: ConsoleFx[F] = consoleFx.asInstanceOf[ConsoleFx[F]] // scalafix:ok DisableSyntax.asInstanceOf

  private val consoleFx = new ConsoleFxF // scalafix:ok DisableSyntax.noFinalVal

  private final class ConsoleFxF[F[*]] extends ConsoleFx[F] {

    override def readLn(implicit fxCtor: FxCtor[F]): F[String] =
      fxCtor.effectOf(scala.io.StdIn.readLine())

    override def readPassword(implicit fxCtor: FxCtor[F]): F[Array[Char]] =
      /* System.console() gives null when the process has no console. */
      fxCtor.flatMapFa(fxCtor.effectOf(Option(System.console()))) {
        case Some(console) =>
          fxCtor.effectOf(console.readPassword())
        case None =>
          fxCtor.errorOf(new NoConsoleException)
      }

    override def putStr(value: String)(implicit fxCtor: FxCtor[F]): F[Unit] =
      fxCtor.effectOf(Console.out.print(value))

    override def putStrLn(value: String)(implicit fxCtor: FxCtor[F]): F[Unit] =
      fxCtor.effectOf(Console.out.println(value))

    override def putErrStr(value: String)(implicit fxCtor: FxCtor[F]): F[Unit] =
      fxCtor.effectOf(Console.err.print(value))

    override def putErrStrLn(value: String)(implicit fxCtor: FxCtor[F]): F[Unit] =
      fxCtor.effectOf(Console.err.println(value))

    @SuppressWarnings(Array("org.wartremover.warts.Recursion"))
    override def readYesNo(prompt: String)(implicit fxCtor: FxCtor[F]): F[YesNo] =
      fxCtor.flatMapFa(putStrLn(prompt)) { _ =>
        fxCtor.flatMapFa(readLn) { line =>
          /* readLn gives null at the end of the input. */
          Option(line) match {
            case Some("y" | "Y") =>
              fxCtor.pureOf(YesNo.yes)
            case Some("n" | "N") =>
              fxCtor.pureOf(YesNo.no)
            case Some(_) =>
              readYesNo(prompt)
            case None =>
              fxCtor.errorOf(new EOFException("Console has reached end of input"))
          }
        }
      }
  }

}
