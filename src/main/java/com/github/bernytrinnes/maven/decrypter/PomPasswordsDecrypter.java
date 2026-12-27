package com.github.bernytrinnes.maven.decrypter;

import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;
import java.util.TreeMap;

import com.github.bernytrinnes.maven.exception.PasswordDecrypterException;
import org.apache.commons.lang3.StringUtils;
import org.apache.maven.model.Model;
import org.apache.maven.model.io.xpp3.MavenXpp3Reader;
import org.codehaus.plexus.util.xml.pull.XmlPullParserException;

/**
 * Decrypt the passwords stored in a file usually named '{@code pom.xml}'.
 */
public class PomPasswordsDecrypter extends AbstractMavenPasswordDecrypter {
   /**
    * Construct a new instance of this decrypter.
    *
    * @param pPomXmlFileName The full path and name of the 'pom.xml' file.
    * @throws IllegalArgumentException If the given file name is invalid, or the file which it depicts does not exist or
    * is not accessible.
    */
   public PomPasswordsDecrypter(final String pPomXmlFileName) {
      super(pPomXmlFileName);
   }
   
   /**
    * Decrypts the passwords stored in the given 'pom.xml' file.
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
      
      final Model pomModel;
      try {
         final var reader = new MavenXpp3Reader();
         pomModel = reader.read(this.fileHandler.getInputStream());
      } catch (final XmlPullParserException | IOException e) {
         throw new PasswordDecrypterException("Could not read the file containing the passwords.", e);
      }
      
      return decryptPomPasswords(pomModel, pMasterPassword);
   }
   
   private Map<DecryptionResultKey, Map<String, String>> decryptPomPasswords(final Model pomModel,
         final String pMasterPassword) {
      final Map<String, String> passwordsDecrypted = new TreeMap<>();
      final Map<String, String> passwordsOther = new TreeMap<>();
      final Map<String, String> passwordsError = new TreeMap<>();
      final var pomProperties = pomModel.getProperties();
      for (String propertyName : pomProperties.stringPropertyNames()) {
         final String propertyValue = pomProperties.getProperty(propertyName);
         if (StringUtils.isEmpty(propertyValue) || !ENCRYPTED_PASSWORD_PATTERN.matcher(propertyValue).matches()) {
            passwordsOther.put(propertyName, propertyValue);
            continue;
         }
         
         try {
            passwordsDecrypted.put(propertyName, decryptPassword(propertyValue, pMasterPassword));
         } catch (final PasswordDecrypterException pIgnored) { // NOSONAR
            passwordsError.put(propertyName, propertyValue);
         }
      }
      return new EnumMap<>(
            Map.of(DecryptionResultKey.DECRYPTED, passwordsDecrypted,
                  DecryptionResultKey.PLAINTEXT, passwordsOther,
                  DecryptionResultKey.ERROR, passwordsError));
   }
}
