package com.github.bernytrinnes.maven;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import com.github.bernytrinnes.maven.helper.ExitCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests for the process entry point of {@code MavenPasswordDecrypter}.
 */
class MavenPasswordDecrypterMainTest {
   private static final String VALID_SETTINGS_SECURITY_FIXTURE = "valid/settings-security.xml";
   private static final String INVALID_SETTINGS_SECURITY_FIXTURE = "invalid/settings-security.xml";
   private static final String VALID_SETTINGS_FIXTURE = "valid/settings.xml";
   private static final String INVALID_SETTINGS_FIXTURE = "invalid/settings.xml";
   private static final String VALID_POM_FIXTURE = "valid/pom.xml";
   private static final String INVALID_POM_FIXTURE = "invalid/pom.xml";
   private static final String MASTER_PASSWORD = "master-password";
   private static final String LINE_SEPARATOR = System.lineSeparator();
   private static final String PARSE_ERROR_MESSAGE = "Could not parse the command line parameters.";
   private static final String MASTER_DECRYPTION_FAILURE_MESSAGE = "Could not decrypt the master password.";
   private static final String SETTINGS_READ_FAILURE_MESSAGE =
         "Could not read the file containing the server passwords.";
   private static final String POM_READ_FAILURE_MESSAGE = "Could not read the file containing the passwords.";
   
   @TempDir
   Path tempDir;
   
   @Test
   void givenNoArguments_whenCallingMainInProcess_thenPrintsRequiredOptionsDiagnosticAndExitsWithInvalidArguments() {
      final MainResult result = runMainInProcess();
      
      assertThat(result.exitCode())
            .as("No arguments should pass the invalid-arguments exit code to the exit handler")
            .isEqualTo(ExitCode.INVALID_ARGUMENTS.getCode());
      assertThat(result.output())
            .as("No arguments should print the required-options diagnostic and usage")
            .contains("At least one of the '-c', '-s', or '-p' options must be given.",
                  "Usage: java -jar maven-password-decrypter.jar <options>",
                  "Options:",
                  "either specify the '-s' and/or '-p' option.")
            .doesNotContain("File '");
   }
   
   private static MainResult runMainInProcess(final String... arguments) {
      final List<Integer> exitCodes = new ArrayList<>();
      final ByteArrayOutputStream output = new ByteArrayOutputStream();
      final PrintStream originalOut = System.out;
      final PrintStream originalErr = System.err;
      MavenPasswordDecrypter.setExitHandler(exitCodes::add);
      try (PrintStream capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8)) {
         System.setOut(capturedOutput);
         System.setErr(capturedOutput);
         MavenPasswordDecrypter.main(arguments);
      } finally {
         System.setOut(originalOut);
         System.setErr(originalErr);
         MavenPasswordDecrypter.setExitHandler(System::exit);
      }
      if (exitCodes.size() != 1) {
         throw new AssertionError("The main method should invoke the configured exit handler exactly once");
      }
      return new MainResult(exitCodes.get(0), output.toString(StandardCharsets.UTF_8));
   }
   
   private static MainResult runMainInSubprocess(final Path pUserHome, final String... arguments)
         throws IOException, InterruptedException {
      final String operatingSystem = System.getProperty("os.name").toLowerCase(Locale.ROOT);
      final String javaExecutable = Path.of(System.getProperty("java.home"), "bin",
            "java" + (operatingSystem.contains("win") ? ".exe" : "")).toString();
      final String testClasspath = System.getProperty("surefire.test.class.path",
            System.getProperty("java.class.path"));
      final List<String> command = new ArrayList<>(List.of(javaExecutable, "-Duser.home=" + pUserHome));
      command.addAll(List.of("-cp", testClasspath, MavenPasswordDecrypter.class.getName()));
      command.addAll(Arrays.asList(arguments));
      
      final Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
      final ExecutorService outputReader = Executors.newSingleThreadExecutor();
      try {
         final Future<String> output = outputReader.submit(
               () -> new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
         if (!process.waitFor(30, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new AssertionError("The CLI subprocess did not terminate within 30 seconds");
         }
         return new MainResult(process.exitValue(), output.get(5, TimeUnit.SECONDS));
      } catch (final ExecutionException | TimeoutException exception) {
         throw new AssertionError("Could not capture the CLI subprocess output", exception);
      } finally {
         outputReader.shutdownNow();
      }
   }
   
   @Test
   void givenHelpOption_whenCallingMainInProcess_thenExitsSuccessfully() {
      final MainResult result = runMainInProcess("--help");
      
      assertThat(result.exitCode())
            .as("The main method should pass the success exit code to the exit handler")
            .isEqualTo(ExitCode.SUCCESS.getCode());
      assertThat(result.output())
            .as("The main method should print the usage to the captured output")
            .contains(expectedUsage());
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
            + "either specify the '-s' and/or '-p' option.";
   }
   
   @Test
   void givenPomOptionWithoutValue_whenCallingMainInProcess_thenExitsWithParseFailure() {
      final MainResult result = runMainInProcess("-p");
      
      assertThat(result.exitCode())
            .as("The main method should pass the parse-failure exit code for a missing required POM path")
            .isEqualTo(ExitCode.ARGUMENTS_PARSE_EXCEPTION.getCode());
      assertThat(result.output())
            .as("The main method should send the parse diagnostic to the captured output")
            .contains(PARSE_ERROR_MESSAGE);
   }
   
   @Test
   void givenValidMasterPasswordFile_whenRunningMain_thenPrintsDecryptedPassword()
         throws URISyntaxException {
      final MainResult result = runMainInProcess("-c", this.loadFixture(VALID_SETTINGS_SECURITY_FIXTURE));
      
      assertThat(result.exitCode())
            .as("A valid master password file should return the success exit code")
            .isEqualTo(ExitCode.SUCCESS.getCode());
      assertThat(result.output())
            .as("A valid master password file should produce the decrypted master password")
            .contains("Decrypted master password: '" + MASTER_PASSWORD + "'.");
   }
   
   private String loadFixture(final String fixtureName) throws URISyntaxException {
      final URL resource = getClass().getClassLoader().getResource(fixtureName);
      assertThat(resource).as("Missing CLI fixture: " + fixtureName).isNotNull();
      return Path.of(resource.toURI()).toString();
   }
   
   @Test
   void givenValidSettingsFiles_whenRunningMain_thenPrintsDecryptedSettingsPasswords()
         throws URISyntaxException {
      final MainResult result = runMainInProcess("-c", this.loadFixture(VALID_SETTINGS_SECURITY_FIXTURE),
            "-s", this.loadFixture(VALID_SETTINGS_FIXTURE));
      
      assertThat(result.exitCode())
            .as("Valid settings files should return the success exit code")
            .isEqualTo(ExitCode.SUCCESS.getCode());
      assertThat(result.output())
            .as("Valid settings files should produce decrypted server password output")
            .contains("Encrypted passwords from a 'settings.xml' file:", "Server: 'server-5', password: 'password5'");
   }
   
   @Test
   void givenMasterOptionWithoutValue_whenRunningMain_thenUsesDefaultMasterPasswordPath()
         throws IOException, InterruptedException, URISyntaxException {
      this.copyFixtureToHome(VALID_SETTINGS_SECURITY_FIXTURE, ".m2/settings-security.xml");
      this.copyFixtureToHome(VALID_SETTINGS_FIXTURE, ".m2/settings.xml");
      
      final MainResult result = runMainInSubprocess(this.tempDir, "-c");
      
      assertThat(result.exitCode())
            .as("A valid default master-password file should return the success exit code")
            .isEqualTo(ExitCode.SUCCESS.getCode());
      assertThat(result.output())
            .as("A bare -c option should use the default master-password file")
            .contains("Decrypted master password: '" + MASTER_PASSWORD + "'.")
            .doesNotContain("Encrypted passwords from a 'settings.xml' file:");
   }
   
   private void copyFixtureToHome(final String fixtureName, final String relativePath)
         throws IOException, URISyntaxException {
      final Path destination = this.tempDir.resolve(relativePath);
      Files.createDirectories(destination.getParent());
      Files.copy(Path.of(this.loadFixture(fixtureName)), destination);
   }
   
   @Test
   void givenSettingsOptionWithoutMasterOption_whenRunningMain_thenUsesDefaultMasterPasswordPath()
         throws IOException, InterruptedException, URISyntaxException {
      this.copyFixtureToHome(VALID_SETTINGS_SECURITY_FIXTURE, ".m2/settings-security.xml");
      
      final MainResult result = runMainInSubprocess(this.tempDir, "-s", this.loadFixture(VALID_SETTINGS_FIXTURE));
      
      assertThat(result.exitCode())
            .as("A valid default master-password file and explicit settings file should succeed")
            .isEqualTo(ExitCode.SUCCESS.getCode());
      assertThat(result.output())
            .as("Settings passwords should be decrypted without displaying the master password")
            .contains("Encrypted passwords from a 'settings.xml' file:", "Server: 'server-5', password: 'password5'")
            .doesNotContain("Decrypted master password:");
   }
   
   @Test
   void givenSettingsOptionWithoutValue_whenRunningMain_thenUsesDefaultSettingsPath()
         throws IOException, InterruptedException, URISyntaxException {
      this.copyFixtureToHome(VALID_SETTINGS_FIXTURE, ".m2/settings.xml");
      
      final MainResult result = runMainInSubprocess(this.tempDir, "-c",
            this.loadFixture(VALID_SETTINGS_SECURITY_FIXTURE), "-s");
      
      assertThat(result.exitCode())
            .as("A valid default settings file should return the success exit code")
            .isEqualTo(ExitCode.SUCCESS.getCode());
      assertThat(result.output())
            .as("A bare -s option should use the default settings.xml file")
            .contains("Encrypted passwords from a 'settings.xml' file:", "Server: 'server-5', password: 'password5'");
   }
   
   @Test
   void givenValidPomFiles_whenRunningMain_thenPrintsDecryptedPomPasswords()
         throws URISyntaxException {
      final MainResult result = runMainInProcess("-c", this.loadFixture(VALID_SETTINGS_SECURITY_FIXTURE),
            "-p", this.loadFixture(VALID_POM_FIXTURE));
      
      assertThat(result.exitCode())
            .as("Valid master password and POM files should return the success exit code")
            .isEqualTo(ExitCode.SUCCESS.getCode());
      assertThat(result.output())
            .as("Valid master password and POM files should produce decrypted property output")
            .contains("Passwords stored in the POM:", "Property: 'property5', password: 'password5'");
   }
   
   @Test
   void givenInvalidMasterPasswordFile_whenRunningMain_thenExitsWithMasterDecryptionFailure()
         throws URISyntaxException {
      final MainResult result = runMainInProcess("-c", this.loadFixture(INVALID_SETTINGS_SECURITY_FIXTURE));
      
      assertThat(result.exitCode())
            .as("An invalid master password file should return the master-decryption exit code")
            .isEqualTo(ExitCode.MASTER_PASSWORD_DECRYPT_EXCEPTION.getCode());
      assertThat(result.output())
            .as("An invalid encrypted master password should be reported before the application exits")
            .contains(MASTER_DECRYPTION_FAILURE_MESSAGE);
   }
   
   @Test
   void givenInvalidSettingsFile_whenRunningMain_thenExitsWithSettingsDecryptionFailure()
         throws URISyntaxException {
      final MainResult result = runMainInProcess("-c", this.loadFixture(VALID_SETTINGS_SECURITY_FIXTURE),
            "-s", this.loadFixture(INVALID_SETTINGS_FIXTURE));
      
      assertThat(result.exitCode())
            .as("An invalid settings document should return the settings-decryption exit code")
            .isEqualTo(ExitCode.SETTINGS_PASSWORD_DECRYPT_EXCEPTION.getCode());
      assertThat(result.output())
            .as("An unreadable settings document should be reported before the application exits")
            .contains(SETTINGS_READ_FAILURE_MESSAGE);
   }
   
   @Test
   void givenInvalidPomFile_whenRunningMain_thenExitsWithPomDecryptionFailure()
         throws URISyntaxException {
      final MainResult result = runMainInProcess("-c", this.loadFixture(VALID_SETTINGS_SECURITY_FIXTURE),
            "-p", this.loadFixture(INVALID_POM_FIXTURE));
      
      assertThat(result.exitCode())
            .as("An invalid POM document should return the POM-decryption exit code")
            .isEqualTo(ExitCode.POM_PASSWORD_DECRYPT_EXCEPTION.getCode());
      assertThat(result.output())
            .as("An unreadable POM document should be reported before the application exits")
            .contains(POM_READ_FAILURE_MESSAGE);
   }
   
   private static final class MainResult {
      private final int exitCode;
      private final String output;
      
      private MainResult(final int pExitCode, final String pOutput) {
         this.exitCode = pExitCode;
         this.output = pOutput;
      }
      
      private int exitCode() {
         return this.exitCode;
      }
      
      private String output() {
         return this.output;
      }
   }
}
