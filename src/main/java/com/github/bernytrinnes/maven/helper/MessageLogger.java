package com.github.bernytrinnes.maven.helper;

import java.util.Objects;

import org.apache.commons.lang3.StringUtils;

/**
 * Print messages to either the system default output or error stream.
 */
@SuppressWarnings({"java:S106", "java:S4507"})
public final class MessageLogger {
   private MessageLogger() {
      // Do nothing, just disallow instantiation
   }
   
   /**
    * Print just a new line on the system default output stream.
    */
   public static void stdout() {
      stdout(null);
   }
   
   /**
    * Print the given message on the system default output stream.
    *
    * @param pMessage The message to be printed, can also be empty or {@code null} to just print a new line.
    */
   public static void stdout(final String pMessage) {
      log(true, pMessage);
   }
   
   private static void log(final boolean pIsStdout, final String pMessage) {
      var loggingMessage = Objects.toString(pMessage, StringUtils.EMPTY);
      var logStream = pIsStdout ? System.out : System.err;
      logStream.println(loggingMessage);
   }
   
   /**
    * Print the given message on the system default error stream.
    *
    * @param pMessage The message to be printed, can also be empty or {@code null} to just print a new line.
    */
   public static void stderr(final String pMessage) {
      log(false, pMessage);
   }
   
   /**
    * Print the details for the given {@code Throwable} on the system default error stream.
    *
    * @param pThrowable The throwable to print its details.
    */
   public static void logException(final Throwable pThrowable) {
      log(false, "Exception details:");
      pThrowable.printStackTrace();
   }
}
