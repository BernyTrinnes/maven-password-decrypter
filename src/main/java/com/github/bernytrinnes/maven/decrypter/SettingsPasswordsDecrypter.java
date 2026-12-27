package com.github.bernytrinnes.maven.decrypter;

import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;
import java.util.TreeMap;

import com.github.bernytrinnes.maven.exception.PasswordDecrypterException;
import org.apache.commons.lang3.StringUtils;
import org.apache.maven.settings.Server;
import org.apache.maven.settings.Settings;
import org.apache.maven.settings.io.xpp3.SettingsXpp3Reader;
import org.codehaus.plexus.util.xml.pull.XmlPullParserException;

/**
 * Decrypt the passwords stored in a file usually named '{@code settings.xml}'.
 */
public class SettingsPasswordsDecrypter extends AbstractMavenPasswordDecrypter {
   /**
    * Construct a new instance of this decrypter.
    *
    * @param pSettingsXmlFileName The full path and name of the 'settings.xml' file.
    * @throws IllegalArgumentException If the given file name is invalid, or the file which it depicts does not exist or
    * is not accessible.
    */
   public SettingsPasswordsDecrypter(final String pSettingsXmlFileName) {
      super(pSettingsXmlFileName);
   }
   
   /**
    * Decrypts the passwords stored in the given 'settings.xml' file.
    *
    * @param pMasterPassword The already decrypted master password, can not be {@code null}.
    * @return {@inheritDoc}
    * @throws IllegalArgumentException If the given master password is {@code null} or empty.
    * @throws PasswordDecrypterException {@inheritDoc}
    */
   @Override
   public Map<DecryptionResultKey, Map<String, String>> decrypt(final String pMasterPassword)
         throws PasswordDecrypterException {
      if (StringUtils.isEmpty(pMasterPassword)) {
         throw new IllegalArgumentException("Master password can not be empty.");
      }
      
      final Settings settings;
      try {
         final var reader = new SettingsXpp3Reader();
         settings = reader.read(this.fileHandler.getInputStream());
      } catch (final XmlPullParserException | IOException e) {
         throw new PasswordDecrypterException("Could not read the file containing the server passwords.", e);
      }
      
      return decryptSettingsPasswords(settings, pMasterPassword);
   }
   
   private Map<DecryptionResultKey, Map<String, String>> decryptSettingsPasswords(final Settings settings,
         final String pMasterPassword) {
      final Map<String, String> passwordsDecrypted = new TreeMap<>();
      final Map<String, String> passwordsPlainText = new TreeMap<>();
      final Map<String, String> passwordsError = new TreeMap<>();
      for (Server server : settings.getServers()) {
         final String encryptedPassword = server.getPassword();
         if (StringUtils.isEmpty(encryptedPassword)) {
            continue;
         }
         
         if (ENCRYPTED_PASSWORD_PATTERN.matcher(encryptedPassword).matches()) {
            try {
               passwordsDecrypted.put(server.getId(), decryptPassword(encryptedPassword, pMasterPassword));
            } catch (final PasswordDecrypterException pIgnored) { //NOSONAR
               passwordsError.put(server.getId(), encryptedPassword);
            }
         } else {
            passwordsPlainText.put(server.getId(), encryptedPassword);
         }
      }
      
      return new EnumMap<>(
            Map.of(DecryptionResultKey.DECRYPTED, passwordsDecrypted,
                  DecryptionResultKey.PLAINTEXT, passwordsPlainText,
                  DecryptionResultKey.ERROR, passwordsError));
   }
}
