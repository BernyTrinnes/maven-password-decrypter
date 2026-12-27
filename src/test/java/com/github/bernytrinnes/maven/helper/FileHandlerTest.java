package com.github.bernytrinnes.maven.helper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests for the class {@code FileHandler}.
 */
class FileHandlerTest {
   private static final String FILE_NAME_INVALID_MESSAGE = "File name '%s' is invalid.";
   private static final String FILE_UNREADABLE_MESSAGE = "File '%s' does not exist, or can not be read.";
   
   @TempDir
   Path tempDir;
   
   @Test
   void givenExistingFile_whenCreatingHandler_thenReturnsRealFileName() throws IOException {
      final Path file = this.tempDir.resolve("passwords.xml");
      Files.writeString(file, "<passwords/>");
      
      final FileHandler fileHandler = new FileHandler(file.toString());
      
      assertThat(fileHandler.getRealFileName())
            .as("The handler should expose the real path of the existing file")
            .isEqualTo(file.toRealPath().toString());
   }
   
   @Test
   void givenNonNormalizedFileName_whenCreatingHandler_thenReturnsNormalizedRealPath() throws IOException {
      final Path file = this.tempDir.resolve("passwords.xml");
      Files.writeString(file, "encrypted password");
      Files.createDirectory(this.tempDir.resolve("unused"));
      final Path nonNormalizedPath = this.tempDir.resolve("unused").resolve("..").resolve(file.getFileName());
      
      final FileHandler fileHandler = new FileHandler(nonNormalizedPath.toString());
      
      assertThat(fileHandler.getRealFileName())
            .as("The handler should normalize the path before exposing it")
            .isEqualTo(file.toRealPath().toString());
   }
   
   @Test
   void givenNullFileName_whenCreatingHandler_thenThrowsIllegalArgumentException() {
      assertInvalidFileName(null, String.format(FILE_NAME_INVALID_MESSAGE, "null"));
   }
   
   private void assertInvalidFileName(final String fileName, final String expectedMessage) {
      assertThatThrownBy(() -> new FileHandler(fileName))
            .as("Invalid file name should be rejected: " + fileName)
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage(expectedMessage);
   }
   
   @Test
   void givenEmptyFileName_whenCreatingHandler_thenThrowsIllegalArgumentException() {
      assertInvalidFileName("", String.format(FILE_NAME_INVALID_MESSAGE, ""));
   }
   
   @Test
   void givenWhitespaceFileName_whenCreatingHandler_thenThrowsIllegalArgumentException() {
      final String whitespaceFileName = " \t\n";
      
      assertInvalidFileName(whitespaceFileName, String.format(FILE_NAME_INVALID_MESSAGE, whitespaceFileName));
   }
   
   @Test
   void givenNonexistentFile_whenCreatingHandler_thenThrowsIllegalArgumentException() {
      final String nonexistentFile = this.tempDir.resolve("missing-passwords.xml").toString();
      
      assertThatThrownBy(() -> new FileHandler(nonexistentFile))
            .as("A nonexistent file should be rejected")
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage(String.format(FILE_UNREADABLE_MESSAGE, nonexistentFile));
   }
   
   @Test
   void givenInvalidPathSyntax_whenCreatingHandler_thenThrowsInvalidPathException() {
      assertThatThrownBy(() -> new FileHandler("\u0000"))
            .as("A path containing a NUL character should be rejected")
            .isInstanceOf(InvalidPathException.class);
   }
   
   @Test
   void givenUnreadableFile_whenCreatingHandler_thenThrowsIllegalArgumentException() throws IOException {
      final Path unreadableFile = this.tempDir.resolve("unreadable-passwords.xml");
      final String unreadableFileName = unreadableFile.toString();
      Files.createFile(unreadableFile);
      assumeTrue(Files.getFileStore(unreadableFile).supportsFileAttributeView("posix"),
            "The filesystem does not support POSIX file permissions");
      Files.setPosixFilePermissions(unreadableFile, Set.of(PosixFilePermission.OWNER_WRITE));
      assumeFalse(Files.isReadable(unreadableFile),
            "The current user can still read the file despite its read permissions being removed");
      
      assertThatThrownBy(() -> new FileHandler(unreadableFileName))
            .as("An unreadable file should be rejected")
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage(String.format(FILE_UNREADABLE_MESSAGE, unreadableFile));
   }
   
   @Test
   void givenFileWithContent_whenOpeningInputStream_thenReadsExactBytes() throws IOException {
      final Path file = this.tempDir.resolve("passwords.xml");
      final byte[] expectedContent = "pässwörd\nsecond line".getBytes(StandardCharsets.UTF_8);
      Files.write(file, expectedContent);
      final FileHandler fileHandler = new FileHandler(file.toString());
      
      try (InputStream inputStream = fileHandler.getInputStream()) {
         assertThat(inputStream.readAllBytes())
               .as("The input stream should return the file's exact bytes")
               .containsExactly(expectedContent);
      }
   }
   
   @Test
   void givenEmptyFile_whenOpeningInputStream_thenReturnsNoBytes() throws IOException {
      final Path file = Files.createFile(this.tempDir.resolve("empty.xml"));
      final FileHandler fileHandler = new FileHandler(file.toString());
      
      try (InputStream inputStream = fileHandler.getInputStream()) {
         assertThat(inputStream.readAllBytes()).as("An empty file should produce an empty stream").isEmpty();
      }
   }
   
   @Test
   void givenHandler_whenOpeningInputStreamMoreThanOnce_thenEachStreamStartsAtBeginning() throws IOException {
      final Path file = this.tempDir.resolve("passwords.xml");
      final byte[] expectedContent = "encrypted value".getBytes(StandardCharsets.UTF_8);
      Files.write(file, expectedContent);
      final FileHandler fileHandler = new FileHandler(file.toString());
      
      try (InputStream firstStream = fileHandler.getInputStream();
            InputStream secondStream = fileHandler.getInputStream()) {
         assertThat(firstStream.read())
               .as("The first stream should begin at byte zero")
               .isEqualTo(expectedContent[0] & 0xff);
         assertThat(secondStream.readAllBytes())
               .as("Every newly opened stream should begin at the start of the file")
               .containsExactly(expectedContent);
      }
   }
   
   @Test
   void givenFileDeletedAfterCreatingHandler_whenOpeningInputStream_thenThrowsIOException() throws IOException {
      final Path file = this.tempDir.resolve("removed.xml");
      Files.writeString(file, "encrypted value");
      final FileHandler fileHandler = new FileHandler(file.toString());
      Files.delete(file);
      
      assertThatThrownBy(fileHandler::getInputStream)
            .as("Opening a stream should fail if the handled file has been deleted")
            .isInstanceOf(IOException.class);
   }
}
