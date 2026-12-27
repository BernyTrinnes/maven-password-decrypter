package com.github.bernytrinnes.maven.decrypter;

import java.util.Map;

import com.github.bernytrinnes.maven.exception.PasswordDecrypterException;
import org.sonatype.plexus.components.sec.dispatcher.DefaultSecDispatcher;
import org.sonatype.plexus.components.sec.dispatcher.SecDispatcherException;
import org.sonatype.plexus.components.sec.dispatcher.SecUtil;
import org.sonatype.plexus.components.sec.dispatcher.model.SettingsSecurity;

/**
 * Decrypt the Maven master password stored in a file usually named '{@code settings-security.xml}'.
 */
public class MasterPasswordDecrypter extends AbstractMavenPasswordDecrypter {
   /**
    * Construct a new instance of this decrypter.
    *
    * @param pSettingsSecurityXmlFileName The full path and name of the file where the master password is stored.
    * @throws IllegalArgumentException If the given file name is invalid, or the file which it depicts does not exist or
    * is not accessible.
    */
   public MasterPasswordDecrypter(final String pSettingsSecurityXmlFileName) {
      super(pSettingsSecurityXmlFileName);
   }
   
   /**
    * Decrypt the Maven master password stored in the given 'settings-security.xml' file.
    *
    * @param pMasterPassword The already decrypted master password, not used here.
    * @return A map containing the results of the decryption. The key of the outer map is always
    * {@code DecryptionResultKey.DECRYPTED}, and the sub-map contains as a key the encrypted master password and as a
    * value the decrypted master password.
    * @throws PasswordDecrypterException If an exception is raised during the decryption process.
    */
   @Override
   public Map<DecryptionResultKey, Map<String, String>> decrypt(final String pMasterPassword)
         throws PasswordDecrypterException {
      final SettingsSecurity settingsSecurity;
      try {
         settingsSecurity = SecUtil.read("file://" + this.fileHandler.getRealFileName(), true);
      } catch (final SecDispatcherException pException) {
         throw new PasswordDecrypterException("Could not read the file containing the master password.", pException);
      }
      
      try {
         return Map.of(DecryptionResultKey.DECRYPTED, Map.of(settingsSecurity.getMaster(),
               decryptPassword(settingsSecurity.getMaster(), DefaultSecDispatcher.SYSTEM_PROPERTY_SEC_LOCATION)));
      } catch (final PasswordDecrypterException pException) {
         throw new PasswordDecrypterException("Could not decrypt the master password.", pException);
      }
   }
}
