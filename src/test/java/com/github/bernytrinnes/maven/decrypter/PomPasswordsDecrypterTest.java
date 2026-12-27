package com.github.bernytrinnes.maven.decrypter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Map;
import java.util.Set;

import com.github.bernytrinnes.maven.exception.PasswordDecrypterException;
import org.codehaus.plexus.util.xml.pull.XmlPullParserException;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests for the class {@code PomPasswordsDecrypter}.
 */
class PomPasswordsDecrypterTest {
   private static final String VALID_POM_FIXTURE = "valid/pom.xml";
   private static final String INVALID_POM_FIXTURE = "invalid/pom.xml";
   private static final String MASTER_PASSWORD = "master-password";
   private static final String MASTER_PASSWORD_EMPTY_MESSAGE = "Master password can not be empty.";
   private static final String FILE_READ_FAILURE_MESSAGE = "Could not read the file containing the passwords.";
   private static final String INVALID_FILE_NAME_MESSAGE = "File name '%s' is invalid.";
   private static final String UNREADABLE_FILE_MESSAGE = "File '%s' does not exist, or can not be read.";
   
   @TempDir
   Path tempDir;
   
   @Test
   void givenValidPomFixture_whenDecrypting_thenReturnsPropertiesByCategory()
         throws URISyntaxException, PasswordDecrypterException {
      final Path pomFile = loadPomFixture(VALID_POM_FIXTURE);
      
      final Map<DecryptionResultKey, Map<String, String>> result =
            new PomPasswordsDecrypter(pomFile.toString()).decrypt(MASTER_PASSWORD);
      
      assertThat(result)
            .as("POM properties should be decrypted, preserved as plaintext, or reported as errors")
            .isEqualTo(Map.of(
                  DecryptionResultKey.DECRYPTED, Map.of("property5", "password5"),
                  DecryptionResultKey.PLAINTEXT, Map.of("property1", "", "property2", "password2"),
                  DecryptionResultKey.ERROR, Map.of(
                        "property3", "{password3}",
                        "property4", "{qD/aRNNYojIH6F+DoB7FKY6YFlYsyQc7635rAhJErI8=}")));
   }
   
   private Path loadPomFixture(final String fixtureName) throws URISyntaxException {
      final URL resource = getClass().getClassLoader().getResource(fixtureName);
      assertThat(resource)
            .as("Missing POM fixture: " + fixtureName)
            .isNotNull();
      return Path.of(resource.toURI());
   }
   
   @ParameterizedTest
   @NullAndEmptySource
   @ValueSource(strings = {" ", "   "})
   void givenInvalidPomFileName_whenCreatingDecrypter_thenThrowsIllegalArgumentException(
         final String invalidFileName) {
      assertThatThrownBy(() -> new PomPasswordsDecrypter(invalidFileName))
            .as("A null, empty, or whitespace-only POM file name should be rejected")
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage(String.format(INVALID_FILE_NAME_MESSAGE, invalidFileName))
            .hasNoCause();
   }
   
   @Test
   void givenNonexistentPomFile_whenCreatingDecrypter_thenThrowsIllegalArgumentException() {
      final String nonexistentFileName = this.tempDir.resolve("missing-pom.xml").toString();
      
      assertThatThrownBy(() -> new PomPasswordsDecrypter(nonexistentFileName))
            .as("A nonexistent POM file should be rejected")
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage(String.format(UNREADABLE_FILE_MESSAGE, nonexistentFileName));
   }
   
   @Test
   void givenUnreadablePomFile_whenCreatingDecrypter_thenThrowsIllegalArgumentException() throws IOException {
      final Path unreadablePomFile = Files.createFile(this.tempDir.resolve("unreadable-pom.xml"));
      Assumptions.assumeTrue(Files.getFileStore(unreadablePomFile).supportsFileAttributeView("posix"),
            "The filesystem does not support POSIX file permissions");
      Files.setPosixFilePermissions(unreadablePomFile, Set.of(PosixFilePermission.OWNER_WRITE));
      Assumptions.assumeFalse(Files.isReadable(unreadablePomFile),
            "The current user can still read the file despite its read permissions being removed");
      final String unreadablePomFileName = unreadablePomFile.toString();
      
      assertThatThrownBy(() -> new PomPasswordsDecrypter(unreadablePomFileName))
            .as("An unreadable POM file should be rejected")
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage(String.format(UNREADABLE_FILE_MESSAGE, unreadablePomFile));
   }
   
   @Test
   void givenNullMasterPassword_whenDecrypting_thenThrowsIllegalArgumentException() throws URISyntaxException {
      final Path pomFile = loadPomFixture(VALID_POM_FIXTURE);
      final PomPasswordsDecrypter pomPasswordsDecrypter = new PomPasswordsDecrypter(pomFile.toString());
      
      assertThatThrownBy(() -> pomPasswordsDecrypter.decrypt(null))
            .as("A null master password should be rejected")
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage(MASTER_PASSWORD_EMPTY_MESSAGE);
   }
   
   @Test
   void givenEmptyMasterPassword_whenDecrypting_thenThrowsIllegalArgumentException() throws URISyntaxException {
      final Path pomFile = loadPomFixture(VALID_POM_FIXTURE);
      final PomPasswordsDecrypter pomPasswordsDecrypter = new PomPasswordsDecrypter(pomFile.toString());
      
      assertThatThrownBy(() -> pomPasswordsDecrypter.decrypt(""))
            .as("An empty master password should be rejected")
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage(MASTER_PASSWORD_EMPTY_MESSAGE);
   }
   
   @Test
   void givenWrongMasterPassword_whenDecrypting_thenReportsEncryptedPropertiesAsErrors()
         throws URISyntaxException, PasswordDecrypterException {
      final Path pomFile = loadPomFixture(VALID_POM_FIXTURE);
      
      final Map<DecryptionResultKey, Map<String, String>> result =
            new PomPasswordsDecrypter(pomFile.toString()).decrypt("wrong-master-password");
      
      assertThat(result)
            .as("Encrypted properties that cannot be decrypted should remain available in the error category")
            .isEqualTo(Map.of(
                  DecryptionResultKey.DECRYPTED, Map.of(),
                  DecryptionResultKey.PLAINTEXT, Map.of("property1", "", "property2", "password2"),
                  DecryptionResultKey.ERROR, Map.of(
                        "property3", "{password3}",
                        "property4", "{qD/aRNNYojIH6F+DoB7FKY6YFlYsyQc7635rAhJErI8=}",
                        "property5", "{V2F2hg2GO0oHZnby2+t801KdGUpGqq7L65YwQpeIe44=}")));
   }
   
   @Test
   void givenPropertiesOutsideFullEncryptionPattern_whenDecrypting_thenReturnsThemAsPlaintext()
         throws IOException, PasswordDecrypterException {
      final Path pomFile = createPomFile(
            "<plain>plain-password</plain>"
                  + "<prefix>prefix{encrypted}</prefix>"
                  + "<suffix>{encrypted}suffix</suffix>"
                  + "<empty-wrapper>{}</empty-wrapper>"
                  + "<empty></empty>");
      
      final Map<DecryptionResultKey, Map<String, String>> result =
            new PomPasswordsDecrypter(pomFile.toString()).decrypt(MASTER_PASSWORD);
      
      assertThat(result)
            .as("Only values wholly wrapped in non-empty braces should be treated as encrypted")
            .isEqualTo(Map.of(
                  DecryptionResultKey.DECRYPTED, Map.of(),
                  DecryptionResultKey.PLAINTEXT, Map.of(
                        "plain", "plain-password",
                        "prefix", "prefix{encrypted}",
                        "suffix", "{encrypted}suffix",
                        "empty-wrapper", "{}",
                        "empty", ""),
                  DecryptionResultKey.ERROR, Map.of()));
   }
   
   private Path createPomFile(final String propertiesXml) throws IOException {
      final Path pomFile = this.tempDir.resolve("pom.xml");
      Files.writeString(pomFile,
            "<project><modelVersion>4.0.0</modelVersion><groupId>org.example</groupId>"
                  + "<artifactId>example</artifactId><version>1.0</version><properties>"
                  + propertiesXml + "</properties></project>");
      return pomFile;
   }
   
   @Test
   void givenPomWithoutProperties_whenDecrypting_thenReturnsEmptyCategories()
         throws IOException, PasswordDecrypterException {
      final Path pomFile = createPomFile("");
      
      final Map<DecryptionResultKey, Map<String, String>> result =
            new PomPasswordsDecrypter(pomFile.toString()).decrypt(MASTER_PASSWORD);
      
      assertThat(result)
            .as("All result categories should be present when the POM has no properties")
            .isEqualTo(Map.of(
                  DecryptionResultKey.DECRYPTED, Map.of(),
                  DecryptionResultKey.PLAINTEXT, Map.of(),
                  DecryptionResultKey.ERROR, Map.of()));
   }
   
   @Test
   void givenInvalidPomFixture_whenDecrypting_thenWrapsReadFailure() throws URISyntaxException {
      final Path pomFile = loadPomFixture(INVALID_POM_FIXTURE);
      
      assertThatThrownBy(() -> new PomPasswordsDecrypter(pomFile.toString()).decrypt(MASTER_PASSWORD))
            .as("An invalid Maven POM should be reported as a password decryption exception")
            .isInstanceOf(PasswordDecrypterException.class)
            .hasMessage(FILE_READ_FAILURE_MESSAGE)
            .hasCauseInstanceOf(XmlPullParserException.class);
   }
   
   @Test
   void givenPomDeletedAfterCreatingDecrypter_whenDecrypting_thenWrapsReadFailure() throws IOException {
      final Path pomFile = createPomFile("");
      final PomPasswordsDecrypter decrypter = new PomPasswordsDecrypter(pomFile.toString());
      Files.delete(pomFile);
      
      assertThatThrownBy(() -> decrypter.decrypt(MASTER_PASSWORD))
            .as("A POM read failure should be wrapped as a decryption exception")
            .isInstanceOf(PasswordDecrypterException.class)
            .hasMessage(FILE_READ_FAILURE_MESSAGE)
            .hasCauseInstanceOf(IOException.class);
   }
}
