package com.github.bernytrinnes.maven.decrypter;

import java.util.Map;
import java.util.regex.Pattern;

import com.github.bernytrinnes.maven.exception.PasswordDecrypterException;
import com.github.bernytrinnes.maven.helper.FileHandler;
import org.sonatype.plexus.components.cipher.DefaultPlexusCipher;
import org.sonatype.plexus.components.cipher.PlexusCipherException;

/**
 * Base class for every Maven password decrypter.
 */
public abstract class AbstractMavenPasswordDecrypter {
   protected static final Pattern ENCRYPTED_PASSWORD_PATTERN = Pattern.compile("\\{.+}");
   
   protected final FileHandler fileHandler;
   
   /**
    * Construct a new instance of the decrypter.
    *
    * @param pFileName The full path and name of the file which contains the passwords to decrypt.
    * @throws IllegalArgumentException If the given file name is invalid, or the file which it depicts does not exist or
    * is not accessible.
    */
   protected AbstractMavenPasswordDecrypter(final String pFileName) {
      this.fileHandler = new FileHandler(pFileName);
   }
   
   /**
    * Decrypts the passwords stored in a file.
    *
    * @param pMasterPassword The already decrypted master password, can be {@code null}.
    * @return A map containing the results of the decryption. The key of the map signals what type of entries are
    * contained, and the sub-map contains the key of the stored password and the (maybe decrypted) password.
    * @throws PasswordDecrypterException If an exception is raised during the decryption process.
    */
   public abstract Map<DecryptionResultKey, Map<String, String>> decrypt(String pMasterPassword)
         throws PasswordDecrypterException;
   
   /**
    * Decrypt an encrypted password using the given pass phrase.
    *
    * @param pEncodedPassword The encoded password.
    * @param pMasterPassword The pass phrase used to decrypt the password.
    * @return The decrypted password
    * @throws PasswordDecrypterException If the password can not be decrypted.
    */
   protected String decryptPassword(final String pEncodedPassword, final String pMasterPassword)
         throws PasswordDecrypterException {
      try {
         return new DefaultPlexusCipher().decryptDecorated(pEncodedPassword, pMasterPassword);
      } catch (final PlexusCipherException e) {
         throw new PasswordDecrypterException(e);
      }
   }
}
