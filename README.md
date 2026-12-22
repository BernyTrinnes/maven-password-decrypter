# Maven Password Decrypter
Since version 2.1.0 Maven supports [password encryption](http://maven.apache.org/guides/mini/guide-encryption.html). \
This tool decrypts these passwords, as long as you have (read) access to the `settings-security.xml` and `settings.xml`
file. The `settings-security.xml` file stores the encrypted master password and the `settings.xml` file stores the
passwords for the servers. Passwords can also be stored in a `pom.xml` file, for example in the properties.
