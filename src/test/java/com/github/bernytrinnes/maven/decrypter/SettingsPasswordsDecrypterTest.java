package com.github.bernytrinnes.maven.decrypter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import com.github.bernytrinnes.maven.exception.PasswordDecrypterException;
import org.codehaus.plexus.util.xml.pull.XmlPullParserException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests for the class {@code SettingsPasswordsDecrypter}.
 */
class SettingsPasswordsDecrypterTest {
   private static final String VALID_SETTINGS_FIXTURE = "valid/settings.xml";
   private static final String INVALID_SETTINGS_FIXTURE = "invalid/settings.xml";
   private static final String MASTER_PASSWORD = "master-password";
   private static final String MASTER_PASSWORD_EMPTY_MESSAGE = "Master password can not be empty.";
   private static final String FILE_READ_FAILURE_MESSAGE = "Could not read the file containing the server passwords.";
   
   @TempDir
   Path tempDir;
   
   @Test
   void givenSettingsWithEachPasswordType_whenDecrypting_thenReturnsPasswordsByCategory() throws URISyntaxException,
         PasswordDecrypterException {
      final Path settingsFile = loadValidSettingsFixture();
      
      final Map<DecryptionResultKey, Map<String, String>> result =
            new SettingsPasswordsDecrypter(settingsFile.toString()).decrypt(MASTER_PASSWORD);
      
      assertThat(result)
            .as("Each non-empty server password should be returned under its correct result category")
            .isEqualTo(Map.of(
                  DecryptionResultKey.DECRYPTED, Map.of("server-5", "password5"),
                  DecryptionResultKey.PLAINTEXT, Map.of("server-2", "password2"),
                  DecryptionResultKey.ERROR, Map.of(
                        "server-3", "{password3}",
                        "server-4", "{qD/aRNNYojIH6F+DoB7FKY6YFlYsyQc7635rAhJErI8=}")));
   }
   
   private Path loadValidSettingsFixture() throws URISyntaxException {
      final URL resource = getClass().getClassLoader().getResource(VALID_SETTINGS_FIXTURE);
      assertThat(resource)
            .as("Missing settings fixture: " + VALID_SETTINGS_FIXTURE)
            .isNotNull();
      return Path.of(resource.toURI());
   }
   
   @Test
   void givenNullMasterPassword_whenDecrypting_thenThrowsIllegalArgumentException() throws URISyntaxException {
      final Path settingsFile = loadValidSettingsFixture();
      final SettingsPasswordsDecrypter settingsPasswordsDecrypter =
            new SettingsPasswordsDecrypter(settingsFile.toString());
      
      assertThatThrownBy(() -> settingsPasswordsDecrypter.decrypt(null))
            .as("A null master password should be rejected")
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage(MASTER_PASSWORD_EMPTY_MESSAGE);
   }
   
   @Test
   void givenEmptyMasterPassword_whenDecrypting_thenThrowsIllegalArgumentException() throws URISyntaxException {
      final Path settingsFile = loadValidSettingsFixture();
      final SettingsPasswordsDecrypter settingsPasswordsDecrypter =
            new SettingsPasswordsDecrypter(settingsFile.toString());
      
      assertThatThrownBy(() -> settingsPasswordsDecrypter.decrypt(""))
            .as("An empty master password should be rejected")
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage(MASTER_PASSWORD_EMPTY_MESSAGE);
   }
   
   @Test
   void givenPasswordsOutsideFullEncryptionPattern_whenDecrypting_thenReturnsThemAsPlaintext() throws IOException,
         PasswordDecrypterException {
      final Path settingsFile = createSettingsFile(
            "<servers>"
                  + server("plain", "plain-password")
                  + server("prefix", "prefix{encrypted}")
                  + server("suffix", "{encrypted}suffix")
                  + server("empty-wrapper", "{}")
                  + "</servers>");
      
      final Map<DecryptionResultKey, Map<String, String>> result =
            new SettingsPasswordsDecrypter(settingsFile.toString()).decrypt(MASTER_PASSWORD);
      
      assertThat(result)
            .as("Only values wholly wrapped in non-empty braces should be treated as encrypted")
            .isEqualTo(Map.of(
                  DecryptionResultKey.DECRYPTED, Map.of(),
                  DecryptionResultKey.PLAINTEXT, Map.of(
                        "plain", "plain-password",
                        "prefix", "prefix{encrypted}",
                        "suffix", "{encrypted}suffix",
                        "empty-wrapper", "{}"),
                  DecryptionResultKey.ERROR, Map.of()));
   }
   
   private Path createSettingsFile(final String serversXml) throws IOException {
      final Path settingsFile = this.tempDir.resolve("settings.xml");
      Files.writeString(settingsFile, "<settings>" + serversXml + "</settings>");
      return settingsFile;
   }
   
   private String server(final String id, final String password) {
      return "<server><id>" + id + "</id><password>" + password + "</password></server>";
   }
   
   @Test
   void givenSettingsWithoutServers_whenDecrypting_thenReturnsEmptyCategories() throws IOException,
         PasswordDecrypterException {
      final Path settingsFile = createSettingsFile("");
      
      final Map<DecryptionResultKey, Map<String, String>> result =
            new SettingsPasswordsDecrypter(settingsFile.toString()).decrypt(MASTER_PASSWORD);
      
      assertThat(result)
            .as("The result should contain all categories even when no server passwords are present")
            .isEqualTo(Map.of(
                  DecryptionResultKey.DECRYPTED, Map.of(),
                  DecryptionResultKey.PLAINTEXT, Map.of(),
                  DecryptionResultKey.ERROR, Map.of()));
   }
   
   @Test
   void givenInvalidSettingsFile_whenDecrypting_thenWrapsReadFailure() throws URISyntaxException {
      final Path settingsFile = loadInvalidSettingsFixture();
      
      assertThatThrownBy(() -> new SettingsPasswordsDecrypter(settingsFile.toString()).decrypt(MASTER_PASSWORD))
            .as("Invalid settings XML should be reported as a password decryption exception")
            .isInstanceOf(PasswordDecrypterException.class)
            .hasMessage(FILE_READ_FAILURE_MESSAGE)
            .hasCauseInstanceOf(XmlPullParserException.class);
   }
   
   private Path loadInvalidSettingsFixture() throws URISyntaxException {
      final URL resource = getClass().getClassLoader().getResource(INVALID_SETTINGS_FIXTURE);
      assertThat(resource)
            .as("Missing settings fixture: " + INVALID_SETTINGS_FIXTURE)
            .isNotNull();
      return Path.of(resource.toURI());
   }
   
   @Test
   void givenSettingsFileDeletedAfterCreatingDecrypter_whenDecrypting_thenWrapsReadFailure() throws IOException {
      final Path settingsFile = createSettingsFile("");
      final SettingsPasswordsDecrypter decrypter = new SettingsPasswordsDecrypter(settingsFile.toString());
      Files.delete(settingsFile);
      
      assertThatThrownBy(() -> decrypter.decrypt(MASTER_PASSWORD))
            .as("A settings file read failure should be wrapped as a decryption exception")
            .isInstanceOf(PasswordDecrypterException.class)
            .hasMessage(FILE_READ_FAILURE_MESSAGE)
            .hasCauseInstanceOf(IOException.class);
   }
}
