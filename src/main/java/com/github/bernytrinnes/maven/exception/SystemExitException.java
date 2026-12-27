package com.github.bernytrinnes.maven.exception;

import com.github.bernytrinnes.maven.helper.ExitCode;

/**
 * Exception to signal that the application should be exited immediately.
 */
public class SystemExitException extends Exception {
   
   private final ExitCode exitCode;
   
   /**
    * Construct a new exception with the specified exit code.
    *
    * @param pExitCode The code which will be returned if the application exits.
    */
   public SystemExitException(final ExitCode pExitCode) {
      this.exitCode = pExitCode;
   }
   
   /**
    * Construct a new exception with the specified exit code and cause.
    *
    * @param pExitCode The code which will be returned if the application exits.
    * @param pCause The cause which is saved for later retrieval by the {@code  getCause()} method. A {@code null}
    * value is permitted, and indicates that the cause is nonexistent or unknown.
    */
   public SystemExitException(final ExitCode pExitCode, final Throwable pCause) {
      super(pCause);
      this.exitCode = pExitCode;
   }
   
   /**
    * Retrieve the application exit code.
    *
    * @return The application exit code.
    */
   public ExitCode getExitCode() {
      return this.exitCode;
   }
}
