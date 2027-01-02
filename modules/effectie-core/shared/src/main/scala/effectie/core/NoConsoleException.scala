package effectie.core

import java.io.IOException

/** The process has no console, for example because its standard input or standard output is redirected.
  *
  * @author Kevin Lee
  * @since 2027-01-02
  */
final class NoConsoleException
    extends IOException(
      "The process has no console. The standard input or the standard output may be redirected."
    )
