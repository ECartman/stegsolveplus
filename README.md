# stegsolveplus
This is A Tool Currently Work In progress 
that is inteded to facilitate doing steganographic analysis. and to do in a way 
that is as much automated.
The goal is to help to solve steganography challenges, or to get clues more easily, and to automate it in the future.

The idea was inspired by **Stegsolve**, the tool by Caesum. I studied what that tool does, but this project does not copy any of its code: everything stegsolveplus does is my own implementation.

the tool Support opening files via File menu or using Drag and Drop 
(in the future we would like to pull data from the Clipboard.) 

examples: 

![Screenshot 2024-09-11 212821](https://github.com/user-attachments/assets/32d37f45-491c-4634-a0cb-b735e9826a9d)

![Screenshot 2024-09-11 212803](https://github.com/user-attachments/assets/51f7febf-21b4-4db4-b5b0-eb858825cf3d)

![image](https://github.com/user-attachments/assets/cf0bce75-f9ae-4f17-a1fc-2e76e0396233)

## Build and run

You need Java 21 and Maven.

1. Run `mvn install` in [AeonPojoBindingLib](https://github.com/ECartman/AeonPojoBindingLib) and in [AeonEdUtils](https://github.com/ECartman/AeonEdUtils). The `pom.xml` of this project has the versions that it needs.
2. Run `mvn package` in this project. It creates two files in `target`. The one that ends with `jar-with-dependencies.jar` has everything inside, so you can copy it and run it alone:

```
java -jar StegsolvePlus-0.7.5-jar-with-dependencies.jar
```

The program creates a `Logs` folder where you run it.

## License

Copyright © 2008-2026 Eduardo Vindas Cordoba.

This program is under the [Mozilla Public License 2.0](LICENSE). In short: you can use it in any program, also in closed and commercial ones. If you distribute changed versions of these files, you must share the source code of those files under the same license. The libraries it uses, and some of its icons, have their own licenses.

Copies published before this license change are under the GPL-2.0.
