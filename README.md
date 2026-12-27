# Maven 3 Password Decrypter
Since version 2.1.0 Maven supports [password encryption](http://maven.apache.org/guides/mini/guide-encryption.html). \
This tool decrypts these passwords, as long as you have (read) access to the `settings-security.xml` and `settings.xml`
file. The `settings-security.xml` file stores the encrypted master password and the `settings.xml` file stores the
passwords for the servers. Passwords can also be stored in a `pom.xml` file, for example in the properties.

This version decrypts passwords encrypted by Maven in version **3.x**.

## Usage
```text
Usage: java -jar maven-password-decrypter.jar <options>

Options:
  -h,--help                       Display this help information.
  or
  -c,--settings-security [<file>] Full path to the file containing the master
                                  password. If the file or the option is
                                  omitted, its default location will be used.
                                  Default: ~/.m2/settings-security.xml
  -s,--settings [<file>]          Full path to the file containing encrypted
                                  server passwords. If the file is omitted, its
                                  default location will be used.
                                  Default: ~/.m2/settings.xml
  -p,--pom <file>                 Full path to file containing passwords
                                  encrypted in properties.
  -X,--debug                      Show execution debug output.

For security reasons, the master password will be displayed only if '-c' is
the only option given.
To decrypt the passwords store in a 'settings.xml' and/or 'pom.xml' file,
either specify the '-s' and/or '-p' option.
```

Decrypt the master password stored in the default `settings-security.xml` file:
```shell
java -jar maven-password-decrypter.jar -c
```

Decrypt the password stored in the default `settings.xml` file:
```shell
java -jar maven-password-decrypter.jar -s
```

Decrypt the password stored in the `pom.xml` file located in the current directory:
```shell
java -jar maven-password-decrypter.jar -p pom.xml
```
