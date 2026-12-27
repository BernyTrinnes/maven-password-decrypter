package com.github.bernytrinnes.maven.decrypter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Map;
import java.util.Set;

import com.github.bernytrinnes.maven.exception.PasswordDecrypterException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.sonatype.plexus.components.sec.dispatcher.SecDispatcherException;

/**
 * Tests for the class {@code MasterPasswordDecrypter}.
 */
class MasterPasswordDecrypterTest {
   private static final String VALID_FIXTURE_DIRECTORY = "valid";
   private static final String INVALID_FIXTURE_DIRECTORY = "invalid";
   private static final String ENCRYPTED_MASTER_PASSWORD = "{zxC8GgdAGr4H8Pp4j3wdW7bEVRSVFLaaX/huA0AwShw=}";
   private static final String MASTER_PASSWORD = "master-password";
   private static final String UNUSED_PASSWORD = "unused password";
   private static final String DECRYPTION_FAILURE_MESSAGE = "Could not decrypt the master password.";
   private static final String FILE_READ_FAILURE_MESSAGE = "Could not read the file containing the master password.";
   
   @TempDir
   Path tempDir;
   
   @Test
   void givenValidEncryptedMasterPasswordAndNullArgument_whenDecrypting_thenReturnsDecryptedMasterPassword()
         throws PasswordDecrypterException, URISyntaxException {
      final Path settingsSecurityFile = loadSettingsSecurityFixture(VALID_FIXTURE_DIRECTORY);
      
      final Map<DecryptionResultKey, Map<String, String>> result =
            new MasterPasswordDecrypter(settingsSecurityFile.toString()).decrypt(null);
      
      assertThat(result)
            .as("The result should map the encrypted master password to its decrypted value")
            .isEqualTo(Map.of(DecryptionResultKey.DECRYPTED, Map.of(ENCRYPTED_MASTER_PASSWORD, MASTER_PASSWORD)));
   }
   
   private Path loadSettingsSecurityFixture(final String fixtureDirectory) throws URISyntaxException {
      final String fixtureResource = fixtureDirectory + "/settings-security.xml";
      final URL resource = getClass().getClassLoader().getResource(fixtureResource);
      
      assertThat(resource)
            .as("Missing settings-security fixture: " + fixtureResource)
            .isNotNull();
      return Path.of(resource.toURI());
   }
   
   @Test
   void givenValidEncryptedMasterPasswordAndSuppliedPassword_whenDecrypting_thenIgnoresSuppliedPassword()
         throws PasswordDecrypterException, URISyntaxException {
      final Path settingsSecurityFile = loadSettingsSecurityFixture(VALID_FIXTURE_DIRECTORY);
      
      final Map<DecryptionResultKey, Map<String, String>> result =
            new MasterPasswordDecrypter(settingsSecurityFile.toString()).decrypt(UNUSED_PASSWORD);
      
      assertThat(result.get(DecryptionResultKey.DECRYPTED))
            .as("Master password decryption should not depend on the supplied password argument")
            .containsEntry(ENCRYPTED_MASTER_PASSWORD, MASTER_PASSWORD);
   }
   
   @Test
   void givenNullFileName_whenCreatingDecrypter_thenThrowsIllegalArgumentException() {
      assertInvalidFileName(null, "File name 'null' is invalid.");
   }
   
   private void assertInvalidFileName(final String fileName, final String expectedMessage) {
      assertThatThrownBy(() -> new MasterPasswordDecrypter(fileName))
            .as("An invalid settings-security file name should be rejected: " + fileName)
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage(expectedMessage);
   }
   
   @Test
   void givenEmptyFileName_whenCreatingDecrypter_thenThrowsIllegalArgumentException() {
      assertInvalidFileName("", "File name '' is invalid.");
   }
   
   @Test
   void givenWhitespaceFileName_whenCreatingDecrypter_thenThrowsIllegalArgumentException() {
      assertInvalidFileName("  ", "File name '  ' is invalid.");
   }
   
   @Test
   void givenNonexistentFile_whenCreatingDecrypter_thenThrowsIllegalArgumentException() {
      final String nonexistentFile = this.tempDir.resolve("missing-settings-security.xml").toString();
      
      assertInvalidFileName(nonexistentFile, "File '" + nonexistentFile + "' does not exist, or can not be read.");
   }
   
   @Test
   void givenUnreadableFile_whenCreatingDecrypter_thenThrowsIllegalArgumentException() throws IOException {
      final Path unreadableFile = this.tempDir.resolve("unreadable-settings-security.xml");
      Files.createFile(unreadableFile);
      assumeTrue(Files.getFileStore(unreadableFile).supportsFileAttributeView("posix"),
            "The filesystem does not support POSIX file permissions");
      Files.setPosixFilePermissions(unreadableFile, Set.of(PosixFilePermission.OWNER_WRITE));
      assumeFalse(Files.isReadable(unreadableFile),
            "The current user can still read the file despite its read permissions being removed");
      
      assertInvalidFileName(unreadableFile.toString(),
            "File '" + unreadableFile + "' does not exist, or can not be read.");
   }
   
   @Test
   void givenFileDeletedAfterCreatingDecrypter_whenDecrypting_thenMapsReadFailure() throws IOException {
      final Path settingsSecurityFile = this.tempDir.resolve("deleted-settings-security.xml");
      Files.writeString(settingsSecurityFile, "<settingsSecurity/>");
      final MasterPasswordDecrypter decrypter = new MasterPasswordDecrypter(settingsSecurityFile.toString());
      Files.delete(settingsSecurityFile);
      
      assertThatThrownBy(() -> decrypter.decrypt(null))
            .as("A file read failure should be wrapped as a decryption exception")
            .isInstanceOf(PasswordDecrypterException.class)
            .hasMessage(FILE_READ_FAILURE_MESSAGE)
            .hasCauseInstanceOf(SecDispatcherException.class);
   }
   
   @Test
   void givenMalformedSettingsSecurityFile_whenDecrypting_thenWrapsReadFailure() throws IOException {
      final Path settingsSecurityFile = this.tempDir.resolve("malformed-settings-security.xml");
      Files.writeString(settingsSecurityFile, "<settingsSecurity>");
      
      assertThatThrownBy(() -> new MasterPasswordDecrypter(settingsSecurityFile.toString()).decrypt(null))
            .as("Malformed XML should be reported as a password decryption exception")
            .isInstanceOf(PasswordDecrypterException.class)
            .hasMessage(FILE_READ_FAILURE_MESSAGE)
            .satisfies(exception -> assertThat(exception.getCause())
                  .as("The underlying settings-security read failure should be preserved")
                  .isNotNull());
   }
   
   @Test
   void givenInvalidEncryptedMasterPassword_whenDecrypting_thenWrapsDecryptionFailure() throws URISyntaxException {
      final Path settingsSecurityFile = loadSettingsSecurityFixture(INVALID_FIXTURE_DIRECTORY);
      
      final PasswordDecrypterException exception = assertDecryptionFailure(settingsSecurityFile, null,
            "An invalid encrypted master password should be reported as a decryption exception");
      
      assertThat(exception.getCause().getCause())
            .as("The cipher exception should remain available in the cause chain")
            .isNotNull();
   }
   
   private PasswordDecrypterException assertDecryptionFailure(final Path settingsSecurityFile, final String password,
         final String assertionMessage) {
      final Throwable thrown =
            catchThrowable(() -> new MasterPasswordDecrypter(settingsSecurityFile.toString()).decrypt(password));
      assertThat(thrown).as(assertionMessage).isInstanceOf(PasswordDecrypterException.class);
      
      final PasswordDecrypterException exception = (PasswordDecrypterException) thrown;
      assertThat(exception)
            .as("The decryption failure should have the documented context message")
            .hasMessage(DECRYPTION_FAILURE_MESSAGE);
      assertThat(exception.getCause())
            .as("The underlying cipher failure should be preserved")
            .isNotNull();
      return exception;
   }
   
   @Test
   void givenInvalidEncryptedMasterPasswordAndSuppliedPassword_whenDecrypting_thenWrapsDecryptionFailure()
         throws URISyntaxException {
      final Path settingsSecurityFile = loadSettingsSecurityFixture(INVALID_FIXTURE_DIRECTORY);
      
      final PasswordDecrypterException exception = assertDecryptionFailure(settingsSecurityFile, UNUSED_PASSWORD,
            "An invalid encrypted master password should not be decrypted when a password argument is supplied");
      assertThat(exception.getCause().getCause())
            .as("The cipher exception should remain available in the cause chain")
            .isNotNull();
   }
}
