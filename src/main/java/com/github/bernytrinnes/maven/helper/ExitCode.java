package com.github.bernytrinnes.maven.helper;

public enum ExitCode {
   /**
    * The application exit code if the processing was successful.
    */
   SUCCESS(0),
   
   /**
    * The application exit code if the CLI arguments are invalid.
    */
   INVALID_ARGUMENTS(10),
   
   /**
    * The application exit code if the commandline parameters could not be parsed.
    */
   ARGUMENTS_PARSE_EXCEPTION(11),
   
   /**
    * The application exit code if the master password could not be decrypted.
    */
   MASTER_PASSWORD_DECRYPT_EXCEPTION(12),
   
   /**
    * The application exit code if a password from a {@code settings.xml} file could not be decrypted.
    */
   SETTINGS_PASSWORD_DECRYPT_EXCEPTION(13),
   
   /**
    * The application exit code if a password from a {@code pom.xml} file could not be decrypted.
    */
   POM_PASSWORD_DECRYPT_EXCEPTION(14);
   
   private final int code;
   
   /**
    * Initialize the value of the enum member.
    */
   ExitCode(int pCode) {
      this.code = pCode;
   }
   
   /**
    * Return the exit code associated with this enum member.
    *
    * @return the exit code associated with this enum member.
    */
   public int getCode() {
      return code;
   }
}
