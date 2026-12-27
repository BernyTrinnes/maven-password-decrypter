package com.github.bernytrinnes.maven;

import java.nio.file.Path;
import java.util.Map;
import java.util.function.IntConsumer;

import com.github.bernytrinnes.maven.decrypter.DecryptionResultKey;
import com.github.bernytrinnes.maven.decrypter.MasterPasswordDecrypter;
import com.github.bernytrinnes.maven.decrypter.PomPasswordsDecrypter;
import com.github.bernytrinnes.maven.decrypter.SettingsPasswordsDecrypter;
import com.github.bernytrinnes.maven.exception.PasswordDecrypterException;
import com.github.bernytrinnes.maven.exception.SystemExitException;
import com.github.bernytrinnes.maven.helper.ExitCode;
import com.github.bernytrinnes.maven.helper.MessageLogger;
import org.apache.commons.cli.CommandLine;
import org.apache.commons.cli.DefaultParser;
import org.apache.commons.cli.Option;
import org.apache.commons.cli.Options;
import org.apache.commons.cli.ParseException;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.StringUtils;

/**
 * The main application entry point.
 */
public final class MavenPasswordDecrypter {
   private static final String OPTION_HELP_SHORT = "h";
   private static final String OPTION_HELP_LONG = "help";
   private static final String OPTION_SETTINGS_SECURITY = "c";
   private static final String OPTION_SETTINGS_SECURITY_LONG = "settings-security";
   private static final String OPTION_SETTINGS = "s";
   private static final String OPTION_SETTINGS_LONG = "settings";
   private static final String OPTION_POM = "p";
   private static final String OPTION_POM_LONG = "pom";
   private static final String OPTION_DEBUG = "X";
   private static final String OPTION_DEBUG_LONG = "debug";
   private static final String DEFAULT_SETTINGS_SECURITY =
         Path.of(System.getProperty("user.home"), ".m2", "settings-security.xml").toString();
   private static final String DEFAULT_SETTINGS =
         Path.of(System.getProperty("user.home"), ".m2", "settings.xml").toString();
   
   private static boolean debugMode;
   private static IntConsumer exitHandler = System::exit;
   
   private MavenPasswordDecrypter() {
      // Do nothing, just disallow instantiation
   }
   
   /**
    * The main entry point for the application.
    *
    * @param pCliArguments The command line arguments.
    */
   @SuppressWarnings("java:S1166")
   public static void main(final String[] pCliArguments) {
      var exitCode = ExitCode.SUCCESS;
      try {
         handle(pCliArguments);
      } catch (final SystemExitException e) {
         exitCode = e.getExitCode();
      }
      exitHandler.accept(exitCode.getCode());
   }
   
   static void setExitHandler(final IntConsumer pExitHandler) {
      exitHandler = pExitHandler;
   }
   
   private static void handle(String[] pCliArguments) throws SystemExitException {
      if (ArrayUtils.isEmpty(pCliArguments)) {
         MessageLogger.stdout("At least one of the '-c', '-s', or '-p' options must be given.");
         MessageLogger.stdout();
         usage();
         throw new SystemExitException(ExitCode.INVALID_ARGUMENTS);
      }
      
      final var commandLine = parseCommandlineArguments(pCliArguments);
      if (commandLine.hasOption(OPTION_HELP_SHORT)) {
         MessageLogger.stdout("Maven Password Decrypter");
         MessageLogger.stdout("  Decrypts the master password stored in a 'settings-security.xml' file,");
         MessageLogger.stdout("  or the passwords for the servers stored in a 'settings.xml', or");
         MessageLogger.stdout("  the passwords stored in the properties of a 'pom.xml' file.");
         MessageLogger.stdout();
         usage();
         return;
      }
      debugMode = commandLine.hasOption(OPTION_DEBUG);
      
      final String decryptedMasterPassword =
            decryptMasterPassword(commandLine.getOptionValue(OPTION_SETTINGS_SECURITY, DEFAULT_SETTINGS_SECURITY));
      if (commandLine.hasOption(OPTION_SETTINGS_SECURITY) && commandLine.getOptions().length == 1) {
         MessageLogger.stdout("Decrypted master password: '" + decryptedMasterPassword + "'.");
      }
      if (commandLine.hasOption(OPTION_SETTINGS)) {
         decryptSettingsPasswords(commandLine.getOptionValue(OPTION_SETTINGS, DEFAULT_SETTINGS),
               decryptedMasterPassword);
      }
      if (commandLine.hasOption(OPTION_POM)) {
         decryptPomPasswords(commandLine.getOptionValue(OPTION_POM), decryptedMasterPassword);
      }
   }
   
   private static CommandLine parseCommandlineArguments(final String[] pCliArguments) throws SystemExitException {
      try {
         return new DefaultParser(false).parse(createCliOptions(), pCliArguments);
      } catch (final ParseException pException) {
         MessageLogger.stderr("Could not parse the command line parameters.");
         throw new SystemExitException(ExitCode.ARGUMENTS_PARSE_EXCEPTION, pException);
      }
   }
   
   private static Options createCliOptions() {
      final var options = new Options();
      options.addOption(Option.builder().option(OPTION_HELP_SHORT).longOpt(OPTION_HELP_LONG).get());
      options.addOption(Option.builder()
            .hasArg().optionalArg(true).numberOfArgs(1)
            .option(OPTION_SETTINGS_SECURITY)
            .longOpt(OPTION_SETTINGS_SECURITY_LONG)
            .get());
      options.addOption(Option.builder()
            .hasArg().optionalArg(true).numberOfArgs(1)
            .option(OPTION_SETTINGS)
            .longOpt(OPTION_SETTINGS_LONG)
            .get());
      options.addOption(Option.builder().hasArg()
            .option(OPTION_POM)
            .longOpt(OPTION_POM_LONG)
            .get());
      options.addOption(Option.builder(OPTION_DEBUG).longOpt(OPTION_DEBUG_LONG).get());
      return options;
   }
   
   private static void usage() {
      MessageLogger.stdout("Usage: java -jar maven-password-decrypter.jar <options>");
      MessageLogger.stdout();
      MessageLogger.stdout("Options:");
      MessageLogger.stdout("  -h,--help                       Display this help information.");
      MessageLogger.stdout("  or");
      MessageLogger.stdout("  -c,--settings-security [<file>] Full path to the file containing the master");
      MessageLogger.stdout("                                  password. If the file or the option is");
      MessageLogger.stdout("                                  omitted, its default location will be used.");
      MessageLogger.stdout("                                  Default: ~/.m2/settings-security.xml");
      MessageLogger.stdout("  -s,--settings [<file>]          Full path to the file containing encrypted");
      MessageLogger.stdout("                                  server passwords. If the file is omitted, its");
      MessageLogger.stdout("                                  default location will be used.");
      MessageLogger.stdout("                                  Default: ~/.m2/settings.xml");
      MessageLogger.stdout("  -p,--pom <file>                 Full path to file containing passwords");
      MessageLogger.stdout("                                  encrypted in properties.");
      MessageLogger.stdout("  -X,--debug                      Show execution debug output.");
      MessageLogger.stdout();
      MessageLogger.stdout("For security reasons, the master password will be displayed only if '-c' is");
      MessageLogger.stdout("the only option given.");
      MessageLogger.stdout("To decrypt the passwords store in a 'settings.xml' and/or 'pom.xml' file,");
      MessageLogger.stdout("either specify the '-s' and/or '-p' option.");
   }
   
   private static String decryptMasterPassword(final String pSettingsSecurityFileName) throws SystemExitException {
      final String decryptedMasterPassword;
      try {
         final var masterPasswordDecrypter = new MasterPasswordDecrypter(pSettingsSecurityFileName);
         final var decryptionResult = masterPasswordDecrypter.decrypt(null);
         decryptedMasterPassword = firstDecryptedMasterPassword(
               decryptionResult.get(DecryptionResultKey.DECRYPTED));
      } catch (final IllegalArgumentException pException) { // NOSONAR
         MessageLogger.stderr(pException.getMessage());
         throw new SystemExitException(ExitCode.INVALID_ARGUMENTS, pException);
      } catch (final PasswordDecrypterException pException) {
         printDebugMessage(pException);
         throw new SystemExitException(ExitCode.MASTER_PASSWORD_DECRYPT_EXCEPTION, pException);
      }
      return decryptedMasterPassword;
   }

   private static String firstDecryptedMasterPassword(final Map<String, String> pDecryptedPasswords) {
      return pDecryptedPasswords.entrySet().stream().findFirst()
            .orElseGet(() -> Map.entry(StringUtils.EMPTY, StringUtils.EMPTY)).getValue();
   }
   
   private static void printDebugMessage(final PasswordDecrypterException pException) {
      MessageLogger.stderr(pException.getMessage());
      if (debugMode) {
         MessageLogger.logException(pException);
      }
   }
   
   private static void decryptSettingsPasswords(final String pSettingsFileName, final String pDecryptedMasterPassword)
         throws SystemExitException {
      final Map<DecryptionResultKey, Map<String, String>> settingsPasswords;
      try {
         final var settingsPasswordsDecrypter = new SettingsPasswordsDecrypter(pSettingsFileName);
         settingsPasswords = settingsPasswordsDecrypter.decrypt(pDecryptedMasterPassword);
      } catch (final IllegalArgumentException pException) { // NOSONAR
         MessageLogger.stderr(pException.getMessage());
         throw new SystemExitException(ExitCode.INVALID_ARGUMENTS, pException);
      } catch (final PasswordDecrypterException pException) {
         printDebugMessage(pException);
         throw new SystemExitException(ExitCode.SETTINGS_PASSWORD_DECRYPT_EXCEPTION, pException);
      }
      handleDecryptedSettingsPasswords(settingsPasswords);
   }
   
   private static void handleDecryptedSettingsPasswords(
         final Map<DecryptionResultKey, Map<String, String>> pSettingsPasswords) {
      MessageLogger.stdout();
      if (pSettingsPasswords.isEmpty()) {
         MessageLogger.stdout("The file does not contain any passwords.");
         return;
      }
      
      final var OUTPUT = "  Server: '%s', password: '%s'";
      final Map<String, String> decryptedPasswords = pSettingsPasswords.get(DecryptionResultKey.DECRYPTED);
      if (!decryptedPasswords.isEmpty()) {
         MessageLogger.stdout("Encrypted passwords from a 'settings.xml' file:");
         for (Map.Entry<String, String> entry : decryptedPasswords.entrySet()) {
            MessageLogger.stdout(String.format(OUTPUT, entry.getKey(), entry.getValue()));
         }
      }
      final Map<String, String> plaintextPasswords = pSettingsPasswords.get(DecryptionResultKey.PLAINTEXT);
      if (!plaintextPasswords.isEmpty()) {
         MessageLogger.stdout("Plain text passwords from the 'settings.xml' file:");
         for (Map.Entry<String, String> entry : plaintextPasswords.entrySet()) {
            MessageLogger.stdout(String.format(OUTPUT, entry.getKey(), entry.getValue()));
         }
      }
      final Map<String, String> errorPasswords = pSettingsPasswords.get(DecryptionResultKey.ERROR);
      if (!errorPasswords.isEmpty()) {
         MessageLogger.stdout("Passwords which could not be decrypted from the 'settings.xml' file:");
         for (Map.Entry<String, String> entry : errorPasswords.entrySet()) {
            MessageLogger.stdout(String.format(OUTPUT, entry.getKey(), entry.getValue()));
         }
      }
   }
   
   private static void decryptPomPasswords(final String pPomFileName, final String pDecryptedMasterPassword)
         throws SystemExitException {
      final Map<DecryptionResultKey, Map<String, String>> pomPasswords;
      try {
         final var pomPasswordsDecrypter = new PomPasswordsDecrypter(pPomFileName);
         pomPasswords = pomPasswordsDecrypter.decrypt(pDecryptedMasterPassword);
      } catch (final IllegalArgumentException pException) { // NOSONAR
         MessageLogger.stderr(pException.getMessage());
         throw new SystemExitException(ExitCode.INVALID_ARGUMENTS, pException);
      } catch (final PasswordDecrypterException pException) {
         printDebugMessage(pException);
         throw new SystemExitException(ExitCode.POM_PASSWORD_DECRYPT_EXCEPTION, pException);
      }
      handleDecryptedPomPasswords(pomPasswords);
   }
   
   private static void handleDecryptedPomPasswords(final Map<DecryptionResultKey, Map<String, String>> pPomPasswords) {
      MessageLogger.stdout();
      if (pPomPasswords.isEmpty()) {
         MessageLogger.stdout("The file does not contain any passwords.");
         return;
      }
      
      final Map<String, String> decryptedPasswords = pPomPasswords.get(DecryptionResultKey.DECRYPTED);
      if (!decryptedPasswords.isEmpty()) {
         MessageLogger.stdout("Passwords stored in the POM:");
         for (Map.Entry<String, String> entry : decryptedPasswords.entrySet()) {
            MessageLogger.stdout(String.format("  Property: '%s', password: '%s'", entry.getKey(), entry.getValue()));
         }
      }
      final Map<String, String> otherEntries = pPomPasswords.get(DecryptionResultKey.PLAINTEXT);
      if (!otherEntries.isEmpty()) {
         MessageLogger.stdout("Possible passwords stored in the POM:");
         for (Map.Entry<String, String> entry : otherEntries.entrySet()) {
            MessageLogger.stdout(String.format("  Property: '%s', value: '%s'", entry.getKey(), entry.getValue()));
         }
      }
      final Map<String, String> errorPasswords = pPomPasswords.get(DecryptionResultKey.ERROR);
      if (!errorPasswords.isEmpty()) {
         MessageLogger.stdout("Passwords stored in the POM which could not be decrypted:");
         for (Map.Entry<String, String> entry : errorPasswords.entrySet()) {
            MessageLogger.stdout(String.format("  Property: '%s', encrypted password?: '%s'", entry.getKey(),
                  entry.getValue()));
         }
      }
   }
}
