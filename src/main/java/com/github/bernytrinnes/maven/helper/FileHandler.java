package com.github.bernytrinnes.maven.helper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.apache.commons.lang3.StringUtils;

/**
 * Handler for the files from which the encrypted passwords will be read.
 */
public class FileHandler {
   private Path fileToHandle;
   
   /**
    * Initialize a new instance of this class.
    *
    * @param pFileName The name of the file to handle.
    * @throws IllegalArgumentException If the given file name is invalid, or the file which it depicts does not exist or
    * is not accessible.
    */
   public FileHandler(final String pFileName) {
      checkFileToHandle(pFileName);
   }
   
   private void checkFileToHandle(final String pFileName) {
      if (StringUtils.isBlank(pFileName)) {
         throw new IllegalArgumentException("File name '" + pFileName + "' is invalid.");
      }
      
      final var filePath = Paths.get(pFileName);
      if (Files.notExists(filePath) || !Files.isReadable(filePath)) {
         throw new IllegalArgumentException("File '" + pFileName + "' does not exist, or can not be read.");
      }
      try {
         this.fileToHandle = filePath.normalize().toRealPath(LinkOption.NOFOLLOW_LINKS);
      } catch (IOException pException) {
         throw new IllegalArgumentException("The path of the file '" + pFileName + "' could not be normalized.",
               pException);
      }
   }
   
   /**
    * Return the real path of the file.
    *
    * @return The real path of the file to handle.
    */
   public String getRealFileName() {
      return this.fileToHandle.toString();
   }
   
   /**
    * Return an {@code InputStream} to be able to read from the file.
    *
    * @return An {@code InputStream} used the read the contents of the file to handle.
    * @throws IOException If an I/O error occurs.
    */
   public InputStream getInputStream() throws IOException {
      return Files.newInputStream(this.fileToHandle);
   }
}
