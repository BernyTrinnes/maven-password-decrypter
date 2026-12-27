package com.github.bernytrinnes.maven;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Stream;

import com.github.bernytrinnes.maven.decrypter.DecryptionResultKey;
import com.github.bernytrinnes.maven.exception.SystemExitException;
import com.github.bernytrinnes.maven.helper.ExitCode;
import org.apache.commons.cli.CommandLine;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests for the command-line application {@code MavenPasswordDecrypter}.
 */
class MavenPasswordDecrypterTest {
   private static final String VALID_SETTINGS_SECURITY_FIXTURE = "valid/settings-security.xml";
   private static final String INVALID_SETTINGS_SECURITY_FIXTURE = "invalid/settings-security.xml";
   private static final String VALID_SETTINGS_FIXTURE = "valid/settings.xml";
   private static final String INVALID_SETTINGS_FIXTURE = "invalid/settings.xml";
   private static final String VALID_POM_FIXTURE = "valid/pom.xml";
   private static final String INVALID_POM_FIXTURE = "invalid/pom.xml";
   private static final String MASTER_PASSWORD = "master-password";
   private static final String LINE_SEPARATOR = System.lineSeparator();
   private static final String PARSE_ERROR_MESSAGE = "Could not parse the command line parameters.";
   private static final String MASTER_FILE_READ_FAILURE_MESSAGE =
         "Could not read the file containing the master password.";
   private static final String MASTER_DECRYPTION_FAILURE_MESSAGE = "Could not decrypt the master password.";
   private static final String SETTINGS_READ_FAILURE_MESSAGE =
         "Could not read the file containing the server passwords.";
   private static final String POM_READ_FAILURE_MESSAGE = "Could not read the file containing the passwords.";
   private static final String EMPTY_PASSWORD_FILE_MESSAGE = "The file does not contain any passwords.";
   
   @TempDir
   Path tempDir;
   
   private PrintStream originalStdout;
   private PrintStream originalStderr;
   private ByteArrayOutputStream stdout;
   private ByteArrayOutputStream stderr;
   
   @BeforeEach
   void setUp() throws ReflectiveOperationException {
      this.originalStdout = System.out;
      this.originalStderr = System.err;
      this.stdout = new ByteArrayOutputStream();
      this.stderr = new ByteArrayOutputStream();
      System.setOut(new PrintStream(this.stdout, true, StandardCharsets.UTF_8));
      System.setErr(new PrintStream(this.stderr, true, StandardCharsets.UTF_8));
      
      final Field debugMode = MavenPasswordDecrypter.class.getDeclaredField("debugMode");
      debugMode.setAccessible(true);
      debugMode.setBoolean(null, false);
   }
   
   @AfterEach
   void tearDown() {
      System.setOut(this.originalStdout);
      System.setErr(this.originalStderr);
   }
   
   @Test
   void givenNullAndEmptyArguments_whenParsing_thenAcceptsNoArguments() {
      assertThat(parseArguments((String[]) null).getOptions())
            .as("A null argument array should be accepted as no command-line options")
            .isEmpty();
      assertThat(parseArguments().getOptions())
            .as("An empty argument array should be accepted as no command-line options")
            .isEmpty();
   }
   
   private static CommandLine parseArguments(final String... cliArguments) {
      try {
         final Method parse = MavenPasswordDecrypter.class.getDeclaredMethod("parseCommandlineArguments",
               String[].class);
         parse.setAccessible(true);
         return (CommandLine) parse.invoke(null, (Object) cliArguments);
      } catch (final InvocationTargetException exception) {
         throw new AssertionError("Unexpected exception while parsing CLI arguments", exception.getCause());
      } catch (final ReflectiveOperationException exception) {
         throw new AssertionError("Could not invoke the CLI argument parser", exception);
      }
   }
   
   @ParameterizedTest
   @MethodSource("invalidCommandLineArguments")
   void givenUnparseableArguments_whenHandling_thenReportsParseFailure(final String[] cliArguments) {
      assertExitCode(ExitCode.ARGUMENTS_PARSE_EXCEPTION, cliArguments);
      
      assertThat(this.stderr())
            .as("Unknown options and required options missing values should report a parse error")
            .isEqualTo(PARSE_ERROR_MESSAGE + LINE_SEPARATOR);
      assertThat(this.stdout())
            .as("Invalid options should not print output to stdout")
            .isEmpty();
   }
   
   private static Stream<Arguments> invalidCommandLineArguments() {
      return Stream.of(
            Arguments.of((Object) new String[]{"--unknown"}),
            Arguments.of((Object) new String[]{"-p"}));
   }
   
   private void assertExitCode(final ExitCode expectedExitCode, final String... cliArguments) {
      final Throwable actual = catchThrowable(() -> handle(cliArguments));
      assertThat(actual)
            .as("The CLI should signal an exit for invalid or failed command handling")
            .isInstanceOf(SystemExitException.class);
      assertThat(((SystemExitException) actual).getExitCode())
            .as("The CLI should select the exit code for the failure category")
            .isEqualTo(expectedExitCode);
   }
   
   private String stderr() {
      return this.stderr.toString(StandardCharsets.UTF_8);
   }
   
   private String stdout() {
      return this.stdout.toString(StandardCharsets.UTF_8);
   }
   
   @ParameterizedTest
   @MethodSource("optionalFileOptions")
   void givenOptionalFileOptionWithoutValue_whenParsing_thenAcceptsOption(final String option,
         final String optionName) {
      final CommandLine commandLine = parseArguments(option);
      
      assertThat(commandLine.hasOption(optionName))
            .as("An optional file option without a value should still be recognized")
            .isTrue();
      assertThat(commandLine.getOptionValue(optionName))
            .as("An omitted optional file value should remain absent for default-path handling")
            .isNull();
   }
   
   private static Stream<Arguments> optionalFileOptions() {
      return Stream.of(
            Arguments.of("-c", "c"),
            Arguments.of("--settings-security", "c"),
            Arguments.of("-s", "s"),
            Arguments.of("--settings", "s"));
   }
   
   @Test
   void givenSettingsOptionWithoutMasterOption_whenHandling_thenUsesDefaultMasterFile() {
      assertExitCode(ExitCode.INVALID_ARGUMENTS, "--settings", this.tempDir.resolve("settings.xml").toString());
      
      assertThat(this.stderr())
            .as("The omitted master-password option should use its default file and report the resulting file error")
            .isNotEmpty();
      assertThat(this.stdout())
            .as("A failed default-file lookup should not print output to stdout")
            .isEmpty();
   }
   
   @ParameterizedTest
   @ValueSource(strings = {"-h", "--help"})
   void givenHelpOption_whenHandling_thenPrintsUsageWithoutRequiringMasterFile(final String helpOption)
         throws SystemExitException {
      handle(helpOption);
      
      assertThat(this.stdout())
            .as("The help option should print complete usage information")
            .isEqualTo(expectedUsage());
      assertThat(this.stderr())
            .as("The help option should not print an error to stderr")
            .isEmpty();
   }
   
   private void handle(final String... cliArguments) throws SystemExitException {
      try {
         final Method handle = MavenPasswordDecrypter.class.getDeclaredMethod("handle", String[].class);
         handle.setAccessible(true);
         handle.invoke(null, (Object) cliArguments);
      } catch (final InvocationTargetException exception) {
         if (exception.getCause() instanceof SystemExitException) {
            throw (SystemExitException) exception.getCause();
         }
         throw new AssertionError("Unexpected exception while handling CLI arguments", exception.getCause());
      } catch (final ReflectiveOperationException exception) {
         throw new AssertionError("Could not invoke the CLI argument handler", exception);
      }
   }
   
   private static String expectedUsage() {
      return "Maven Password Decrypter" + LINE_SEPARATOR
            + "  Decrypts the master password stored in a 'settings-security.xml' file," + LINE_SEPARATOR
            + "  or the passwords for the servers stored in a 'settings.xml', or" + LINE_SEPARATOR
            + "  the passwords stored in the properties of a 'pom.xml' file." + LINE_SEPARATOR + LINE_SEPARATOR
            + "Usage: java -jar maven-password-decrypter.jar <options>" + LINE_SEPARATOR + LINE_SEPARATOR
            + "Options:" + LINE_SEPARATOR
            + "  -h,--help                       Display this help information." + LINE_SEPARATOR
            + "  or" + LINE_SEPARATOR
            + "  -c,--settings-security [<file>] Full path to the file containing the master" + LINE_SEPARATOR
            + "                                  password. If the file or the option is" + LINE_SEPARATOR
            + "                                  omitted, its default location will be used." + LINE_SEPARATOR
            + "                                  Default: ~/.m2/settings-security.xml" + LINE_SEPARATOR
            + "  -s,--settings [<file>]          Full path to the file containing encrypted" + LINE_SEPARATOR
            + "                                  server passwords. If the file is omitted, its" + LINE_SEPARATOR
            + "                                  default location will be used." + LINE_SEPARATOR
            + "                                  Default: ~/.m2/settings.xml" + LINE_SEPARATOR
            + "  -p,--pom <file>                 Full path to file containing passwords" + LINE_SEPARATOR
            + "                                  encrypted in properties." + LINE_SEPARATOR
            + "  -X,--debug                      Show execution debug output." + LINE_SEPARATOR
            + LINE_SEPARATOR
            + "For security reasons, the master password will be displayed only if '-c' is" + LINE_SEPARATOR
            + "the only option given." + LINE_SEPARATOR
            + "To decrypt the passwords store in a 'settings.xml' and/or 'pom.xml' file," + LINE_SEPARATOR
            + "either specify the '-s' and/or '-p' option." + LINE_SEPARATOR;
   }
   
   @ParameterizedTest
   @ValueSource(strings = {"-c", "--settings-security"})
   void givenValidMasterPasswordFile_whenHandling_thenPrintsDecryptedMasterPassword(final String option)
         throws URISyntaxException, SystemExitException {
      handle(option, loadFixture(VALID_SETTINGS_SECURITY_FIXTURE));
      
      assertThat(this.stdout())
            .as("The master password should be printed when no other password file is requested")
            .isEqualTo("Decrypted master password: '" + MASTER_PASSWORD + "'." + LINE_SEPARATOR);
      assertThat(this.stderr())
            .as("Successful master-password decryption should not print an error to stderr")
            .isEmpty();
   }

   @Test
   void givenNoDecryptedMasterPasswordEntries_whenSelectingPassword_thenReturnsEmptyString()
         throws ReflectiveOperationException {
      final Method method = MavenPasswordDecrypter.class.getDeclaredMethod("firstDecryptedMasterPassword", Map.class);
      method.setAccessible(true);

      assertThat(method.invoke(null, Map.of()))
            .as("An empty decrypted-password map should select an empty fallback password")
            .isEqualTo("");
   }
   
   private String loadFixture(final String fixtureName) throws URISyntaxException {
      final URL resource = getClass().getClassLoader().getResource(fixtureName);
      assertThat(resource).as("Missing CLI fixture: " + fixtureName).isNotNull();
      return Path.of(resource.toURI()).toString();
   }
   
   @ParameterizedTest
   @ValueSource(strings = {"-X", "--debug"})
   void givenDebugOption_whenHandlingValidMasterFile_thenDoesNotPrintDecryptedPassword(final String debugOption)
         throws URISyntaxException, SystemExitException {
      handle("-c", loadFixture(VALID_SETTINGS_SECURITY_FIXTURE), debugOption);
      
      assertThat(this.stdout())
            .as("The decrypted master password should only be printed when -c is the only option")
            .isEmpty();
      assertThat(this.stderr())
            .as("Successful master-password decryption in debug mode should not print an error to stderr")
            .isEmpty();
   }
   
   @ParameterizedTest
   @MethodSource("settingsOptions")
   void givenValidSettingsFile_whenHandling_thenPrintsAllPasswordCategories(final String settingsOption)
         throws URISyntaxException, SystemExitException {
      handle("-c", loadFixture(VALID_SETTINGS_SECURITY_FIXTURE), settingsOption,
            loadFixture(VALID_SETTINGS_FIXTURE));
      
      assertThat(this.stdout())
            .as("Settings output should include decrypted, plaintext, and failed password entries")
            .isEqualTo(expectedSettingsOutput());
      assertThat(this.stderr())
            .as("Successful settings decryption should not print an error to stderr")
            .isEmpty();
   }
   
   private static Stream<Arguments> settingsOptions() {
      return Stream.of(Arguments.of("-s"), Arguments.of("--settings"));
   }
   
   private static String expectedSettingsOutput() {
      return LINE_SEPARATOR
            + "Encrypted passwords from a 'settings.xml' file:" + LINE_SEPARATOR
            + "  Server: 'server-5', password: 'password5'" + LINE_SEPARATOR
            + "Plain text passwords from the 'settings.xml' file:" + LINE_SEPARATOR
            + "  Server: 'server-2', password: 'password2'" + LINE_SEPARATOR
            + "Passwords which could not be decrypted from the 'settings.xml' file:" + LINE_SEPARATOR
            + "  Server: 'server-3', password: '{password3}'" + LINE_SEPARATOR
            + "  Server: 'server-4', password: '{qD/aRNNYojIH6F+DoB7FKY6YFlYsyQc7635rAhJErI8=}'" + LINE_SEPARATOR;
   }
   
   @Test
   void givenEmptySettingsPasswordResults_whenHandling_thenReportsNoPasswords() {
      handleEmptyPasswordResults("handleDecryptedSettingsPasswords");
      
      assertThat(this.stdout())
            .as("Empty settings password results should report that the file contains no passwords")
            .isEqualTo(LINE_SEPARATOR + EMPTY_PASSWORD_FILE_MESSAGE + LINE_SEPARATOR);
      assertThat(this.stderr())
            .as("Empty settings password results should not print an error to stderr")
            .isEmpty();
   }
   
   private void handleEmptyPasswordResults(final String handlerName) {
      handlePasswordResults(handlerName, Map.of());
   }
   
   private void handlePasswordResults(final String handlerName,
         final Map<DecryptionResultKey, Map<String, String>> passwordResults) {
      try {
         final Method handler = MavenPasswordDecrypter.class.getDeclaredMethod(handlerName, Map.class);
         handler.setAccessible(true);
         handler.invoke(null, passwordResults);
      } catch (final ReflectiveOperationException exception) {
         throw new AssertionError("Could not invoke the password result handler", exception);
      }
   }
   
   @Test
   void givenSettingsResultsWithEmptyCategories_whenHandling_thenPrintsNoCategoryDetails() {
      handlePasswordResults("handleDecryptedSettingsPasswords", emptyPasswordCategories());
      
      assertThat(this.stdout())
            .as("Empty settings password categories should not print category headings or entries")
            .isEqualTo(LINE_SEPARATOR);
      assertThat(this.stderr())
            .as("Empty settings password categories should not print an error to stderr")
            .isEmpty();
   }
   
   private static Map<DecryptionResultKey, Map<String, String>> emptyPasswordCategories() {
      return Map.of(
            DecryptionResultKey.DECRYPTED, Map.of(),
            DecryptionResultKey.PLAINTEXT, Map.of(),
            DecryptionResultKey.ERROR, Map.of());
   }
   
   @ParameterizedTest
   @MethodSource("pomOptions")
   void givenValidPomFile_whenHandling_thenPrintsAllPropertyCategories(final String pomOption)
         throws URISyntaxException, SystemExitException {
      handle("--settings-security", loadFixture(VALID_SETTINGS_SECURITY_FIXTURE), pomOption,
            loadFixture(VALID_POM_FIXTURE));
      
      assertThat(this.stdout())
            .as("POM output should include decrypted, plaintext, and failed password properties")
            .isEqualTo(expectedPomOutput());
      assertThat(this.stderr())
            .as("Successful POM decryption should not print an error to stderr")
            .isEmpty();
   }
   
   private static Stream<Arguments> pomOptions() {
      return Stream.of(Arguments.of("-p"), Arguments.of("--pom"));
   }
   
   private static String expectedPomOutput() {
      return LINE_SEPARATOR
            + "Passwords stored in the POM:" + LINE_SEPARATOR
            + "  Property: 'property5', password: 'password5'" + LINE_SEPARATOR
            + "Possible passwords stored in the POM:" + LINE_SEPARATOR
            + "  Property: 'property1', value: ''" + LINE_SEPARATOR
            + "  Property: 'property2', value: 'password2'" + LINE_SEPARATOR
            + "Passwords stored in the POM which could not be decrypted:" + LINE_SEPARATOR
            + "  Property: 'property3', encrypted password?: '{password3}'" + LINE_SEPARATOR
            + "  Property: 'property4', encrypted password?: '{qD/aRNNYojIH6F+DoB7FKY6YFlYsyQc7635rAhJErI8=}'" +
            LINE_SEPARATOR;
   }
   
   @Test
   void givenEmptyPomPasswordResults_whenHandling_thenReportsNoPasswords() {
      handleEmptyPasswordResults("handleDecryptedPomPasswords");
      
      assertThat(this.stdout())
            .as("Empty POM password results should report that the file contains no passwords")
            .isEqualTo(LINE_SEPARATOR + EMPTY_PASSWORD_FILE_MESSAGE + LINE_SEPARATOR);
      assertThat(this.stderr())
            .as("Empty POM password results should not print an error to stderr")
            .isEmpty();
   }
   
   @Test
   void givenPomResultsWithEmptyCategories_whenHandling_thenPrintsNoCategoryDetails() {
      handlePasswordResults("handleDecryptedPomPasswords", emptyPasswordCategories());
      
      assertThat(this.stdout())
            .as("Empty POM password categories should not print category headings or entries")
            .isEqualTo(LINE_SEPARATOR);
      assertThat(this.stderr())
            .as("Empty POM password categories should not print an error to stderr")
            .isEmpty();
   }
   
   @Test
   void givenSettingsAndPomFiles_whenHandling_thenPrintsResultsInOptionProcessingOrder()
         throws URISyntaxException, SystemExitException {
      handle("-c", loadFixture(VALID_SETTINGS_SECURITY_FIXTURE),
            "-s", loadFixture(VALID_SETTINGS_FIXTURE),
            "--pom", loadFixture(VALID_POM_FIXTURE));
      
      assertThat(this.stdout())
            .as("When both files are requested, settings results should precede POM results")
            .isEqualTo(expectedSettingsOutput() + expectedPomOutput());
      assertThat(this.stderr())
            .as("Successful settings and POM decryption should not print an error to stderr")
            .isEmpty();
   }
   
   @Test
   void givenNonexistentMasterPasswordFile_whenHandling_thenReportsInvalidArguments() {
      final String missingFile = this.tempDir.resolve("missing-settings-security.xml").toString();
      
      assertExitCode(ExitCode.INVALID_ARGUMENTS, "-c", missingFile);
      
      assertThat(this.stderr())
            .as("A nonexistent required master-password file should report its validation error")
            .isEqualTo("File '" + missingFile + "' does not exist, or can not be read." + LINE_SEPARATOR);
      assertThat(this.stdout())
            .as("A nonexistent required master-password file should not print output to stdout")
            .isEmpty();
   }
   
   @Test
   void givenMalformedMasterPasswordFile_whenHandling_thenUsesMasterDecryptionExitCode() throws IOException {
      final Path malformedFile = this.tempDir.resolve("malformed-settings-security.xml");
      Files.writeString(malformedFile, "<settingsSecurity>");
      
      assertExitCode(ExitCode.MASTER_PASSWORD_DECRYPT_EXCEPTION, "-c", malformedFile.toString());
      
      assertThat(this.stderr())
            .as("Malformed master-password XML should report the wrapped file-read error")
            .isEqualTo(MASTER_FILE_READ_FAILURE_MESSAGE + LINE_SEPARATOR);
      assertThat(this.stdout())
            .as("Malformed master-password XML should not print output to stdout")
            .isEmpty();
   }
   
   @Test
   void givenInvalidEncryptedMasterPassword_whenHandling_thenUsesMasterDecryptionExitCode() throws URISyntaxException {
      assertExitCode(ExitCode.MASTER_PASSWORD_DECRYPT_EXCEPTION, "-c",
            loadFixture(INVALID_SETTINGS_SECURITY_FIXTURE));
      
      assertThat(this.stderr())
            .as("An unreadable master ciphertext should be reported as a master decryption failure")
            .isEqualTo(MASTER_DECRYPTION_FAILURE_MESSAGE + LINE_SEPARATOR);
      assertThat(this.stdout())
            .as("A master decryption failure should not print output to stdout")
            .isEmpty();
   }
   
   @Test
   void givenInvalidEncryptedMasterPasswordAndDebugOption_whenHandling_thenLogsExceptionDetails()
         throws URISyntaxException {
      assertExitCode(ExitCode.MASTER_PASSWORD_DECRYPT_EXCEPTION, "-c",
            loadFixture(INVALID_SETTINGS_SECURITY_FIXTURE), "--debug");
      
      assertThat(this.stderr())
            .as("Debug mode should retain the user-facing failure and print the exception details")
            .startsWith(MASTER_DECRYPTION_FAILURE_MESSAGE + LINE_SEPARATOR + "Exception details:" + LINE_SEPARATOR)
            .contains("PasswordDecrypterException");
      assertThat(this.stdout())
            .as("Debug details for a master decryption failure should not print output to stdout")
            .isEmpty();
   }
   
   @Test
   void givenNonexistentSettingsFile_whenHandling_thenReportsInvalidArguments() throws URISyntaxException {
      final String missingFile = this.tempDir.resolve("missing-settings.xml").toString();
      
      assertExitCode(ExitCode.INVALID_ARGUMENTS, "-c", loadFixture(VALID_SETTINGS_SECURITY_FIXTURE),
            "-s", missingFile);
      
      assertThat(this.stderr())
            .as("A nonexistent settings file should be rejected after the master password is read")
            .isEqualTo("File '" + missingFile + "' does not exist, or can not be read." + LINE_SEPARATOR);
      assertThat(this.stdout())
            .as("A nonexistent settings file should not print output to stdout")
            .isEmpty();
   }
   
   @Test
   void givenInvalidSettingsFile_whenHandling_thenUsesSettingsDecryptionExitCode() throws URISyntaxException {
      assertExitCode(ExitCode.SETTINGS_PASSWORD_DECRYPT_EXCEPTION, "-c",
            loadFixture(VALID_SETTINGS_SECURITY_FIXTURE), "--settings", loadFixture(INVALID_SETTINGS_FIXTURE));
      
      assertThat(this.stderr())
            .as("An invalid settings document should report the wrapped settings-read error")
            .isEqualTo(SETTINGS_READ_FAILURE_MESSAGE + LINE_SEPARATOR);
      assertThat(this.stdout())
            .as("An invalid settings document should not print output to stdout")
            .isEmpty();
   }
   
   @Test
   void givenNonexistentPomFile_whenHandling_thenReportsInvalidArguments() throws URISyntaxException {
      final String missingFile = this.tempDir.resolve("missing-pom.xml").toString();
      
      assertExitCode(ExitCode.INVALID_ARGUMENTS, "--settings-security",
            loadFixture(VALID_SETTINGS_SECURITY_FIXTURE), "--pom", missingFile);
      
      assertThat(this.stderr())
            .as("A nonexistent POM file should be rejected after the master password is read")
            .isEqualTo("File '" + missingFile + "' does not exist, or can not be read." + LINE_SEPARATOR);
      assertThat(this.stdout())
            .as("A nonexistent POM file should not print output to stdout")
            .isEmpty();
   }
   
   @Test
   void givenInvalidPomFile_whenHandling_thenUsesPomDecryptionExitCode() throws URISyntaxException {
      assertExitCode(ExitCode.POM_PASSWORD_DECRYPT_EXCEPTION, "-c",
            loadFixture(VALID_SETTINGS_SECURITY_FIXTURE), "-p", loadFixture(INVALID_POM_FIXTURE));
      
      assertThat(this.stderr())
            .as("An invalid POM document should report the wrapped POM-read error")
            .isEqualTo(POM_READ_FAILURE_MESSAGE + LINE_SEPARATOR);
      assertThat(this.stdout())
            .as("An invalid POM document should not print output to stdout")
            .isEmpty();
   }
}
