package com.github.bernytrinnes.maven.decrypter;

/**
 * Enum of all key used to store the result of a decryption.
 */
public enum DecryptionResultKey {
   /**
    * Decrypted passwords.
    */
   DECRYPTED,
   
   /**
    * Passwords which are in plain text, or other entries which seem to be passwords.
    */
   PLAINTEXT,
   
   /**
    * Passwords which could not be decrypted.
    */
   ERROR
}
