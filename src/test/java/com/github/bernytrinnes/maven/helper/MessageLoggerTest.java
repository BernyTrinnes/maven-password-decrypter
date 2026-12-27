package com.github.bernytrinnes.maven.helper;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests for the class {@code MessageLogger}.
 */
public class MessageLoggerTest {
   private static final String OUTPUT_MESSAGE = "output message";
   private static final String ERROR_MESSAGE = "error message";
   private static final String EXCEPTION_MESSAGE = "exception message";
   private static final String CAUSE_MESSAGE = "cause message";
   private static final String EXCEPTION_LOG_MESSAGE = "Exception details:";
   private static final String LINE_SEPARATOR = System.lineSeparator();
   
   private PrintStream originalStdout;
   private PrintStream originalStderr;
   private ByteArrayOutputStream stdout;
   private ByteArrayOutputStream stderr;
   
   @BeforeEach
   void setUp() {
      this.originalStdout = System.out;
      this.originalStderr = System.err;
      this.stdout = new ByteArrayOutputStream();
      this.stderr = new ByteArrayOutputStream();
      System.setOut(new PrintStream(this.stdout, true, StandardCharsets.UTF_8));
      System.setErr(new PrintStream(this.stderr, true, StandardCharsets.UTF_8));
   }
   
   @AfterEach
   void tearDown() {
      System.setOut(this.originalStdout);
      System.setErr(this.originalStderr);
   }
   
   @Test
   void givenMessage_whenCallingStdout_thenAddsLineSeparator() {
      MessageLogger.stdout(OUTPUT_MESSAGE);
      
      assertThat(this.stdout.toString(StandardCharsets.UTF_8))
            .as("A stdout message should be followed by the platform line separator")
            .isEqualTo(OUTPUT_MESSAGE + LINE_SEPARATOR);
      assertThat(this.stderr.toString(StandardCharsets.UTF_8))
            .as("Writing to stdout should not write to stderr")
            .isEmpty();
   }
   
   @Test
   void givenNoMessage_whenCallingStdout_thenLogsNewline() {
      MessageLogger.stdout();
      
      assertThat(this.stdout.toString(StandardCharsets.UTF_8))
            .as("Calling stdout without a message should write a line separator")
            .isEqualTo(LINE_SEPARATOR);
      assertThat(this.stderr.toString(StandardCharsets.UTF_8))
            .as("Calling stdout should not write to stderr")
            .isEmpty();
   }
   
   @Test
   void givenNullAndEmptyMessages_whenCallingStdout_thenLogsNewlines() {
      MessageLogger.stdout(null);
      MessageLogger.stdout("");
      
      assertThat(this.stdout.toString(StandardCharsets.UTF_8))
            .as("Null and empty stdout messages should each produce a line separator")
            .isEqualTo(LINE_SEPARATOR + LINE_SEPARATOR);
      assertThat(this.stderr.toString(StandardCharsets.UTF_8))
            .as("Calling stdout with null or empty messages should not write to stderr")
            .isEmpty();
   }
   
   @Test
   void givenMessage_whenCallingStderr_thenAddsLineSeparator() {
      MessageLogger.stderr(ERROR_MESSAGE);
      
      assertThat(this.stderr.toString(StandardCharsets.UTF_8))
            .as("A stderr message should be followed by the platform line separator")
            .isEqualTo(ERROR_MESSAGE + LINE_SEPARATOR);
      assertThat(this.stdout.toString(StandardCharsets.UTF_8))
            .as("Writing to stderr should not write to stdout")
            .isEmpty();
   }
   
   @Test
   void givenNullAndEmptyMessages_whenCallingStderr_thenLogsNewlines() {
      MessageLogger.stderr(null);
      MessageLogger.stderr("");
      
      assertThat(this.stderr.toString(StandardCharsets.UTF_8))
            .as("Null and empty stderr messages should each produce a line separator")
            .isEqualTo(LINE_SEPARATOR + LINE_SEPARATOR);
      assertThat(this.stdout.toString(StandardCharsets.UTF_8))
            .as("Calling stderr with null or empty messages should not write to stdout")
            .isEmpty();
   }
   
   @Test
   void givenThrowableWithCause_whenCallingLogException_thenPrintsThrowableDetailsToStandardError() {
      final IllegalArgumentException cause = new IllegalArgumentException(CAUSE_MESSAGE);
      final RuntimeException exception = new RuntimeException(EXCEPTION_MESSAGE, cause);
      
      MessageLogger.logException(exception);
      
      assertThat(this.stderr.toString(StandardCharsets.UTF_8))
            .as("Logging a throwable should include its message and cause details on stderr")
            .startsWith(EXCEPTION_LOG_MESSAGE + LINE_SEPARATOR + RuntimeException.class.getName() + ": "
                  + EXCEPTION_MESSAGE + LINE_SEPARATOR)
            .contains("Caused by: " + IllegalArgumentException.class.getName() + ": " + CAUSE_MESSAGE);
      assertThat(this.stdout.toString(StandardCharsets.UTF_8))
            .as("Logging a throwable should not write its details to stdout")
            .isEmpty();
   }
}
