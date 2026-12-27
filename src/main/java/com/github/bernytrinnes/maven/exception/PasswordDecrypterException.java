package com.github.bernytrinnes.maven.exception;

/**
 * Exception which will be thrown if a password can not be decrypted.
 */
public class PasswordDecrypterException extends Exception {
   /**
    * Construct a new exception with the specified detail message and cause.
    *
    * @param pMessage The detail message.
    * @param pCause The cause. A {@code null} value is permitted, and indicates that the cause is nonexistent or
    * unknown.
    */
   public PasswordDecrypterException(final String pMessage, final Throwable pCause) {
      super(pMessage, pCause);
   }
   
   /**
    * Construct a new exception with the specified cause and a detail message of
    * {@code (cause==null ? null : cause.toString())}.
    *
    * @param pCause The cause. A {@code null} value is permitted, and indicates that the cause is nonexistent or
    * unknown.
    */
   public PasswordDecrypterException(final Throwable pCause) {
      super(pCause);
   }
}
