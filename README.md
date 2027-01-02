# stegsolveplus

A desktop tool to look for hidden data in images (steganography). It opens an image, creates about 40 different views of it, and shows its text and metadata. You only have to look for something strange.

It helps to solve steganography challenges, or to get clues more easily. It is still a work in progress, and the goal is to automate more of the search in the future.

## What it can find

This picture of a tree looks normal, but there is another picture in its lowest bits:

| The image | What the program finds |
|---|---|
| ![The program with a picture of a tree](docs/images/tree-original.png) | ![The program with the picture of a cat that was hidden in the tree](docs/images/tree-cat.png) |

All the views are in one place. Double-click one to open it in its own tab:

![The views of the tree, and one of them shows a cat](docs/images/tree-results.png)

Each bit of each color has its own view. Here, the lowest blue bit has a hidden text:

![The blue bits of a picture of a ship, and the first one shows the text uCTF{mizzen}](docs/images/ship-bits.png)

## What it does

- **Bits:** one view for each bit of red, green, blue and transparency, and views of two bits together. 16-bit images also have views for the 8 lowest bits of each color, and of the transparency.
- **Colors:** each color alone, gray scale, the pixels where red, green and blue are equal, and inverted bits, hue, saturation and brightness.
- **Text and metadata:** the metadata of the image, and the text inside the file, also after the end of the image.
- **Damaged images:** it shows the part of the image that can be read, with a warning. This does not always work with WebP.
- **Formats:** PNG, JPG, GIF (only the first picture), BMP, TIFF and WebP (only the first picture).
- **Ways to open an image:** "Open File", "Open Link", "Open Clipboard", or drag and drop. The last two accept files, links, paths, Base64 images and copied images. A list of links opens one tab for each link, and the source of a web page (HTML) opens its images. If there are more than 10, the program asks first. In a normal text, it opens the links that end like an image, for example `.png`. If there are none, it asks before it opens the others. To stay fast, it reads at most 1 million characters, 100 paths and 100 links of a text, and it tells you if there was more. If this is slow, a bar below the menu shows that the program is looking for images. A copied image, like a screenshot, has only pixels: there is no metadata and no text.

## How to use it

1. Open an image from the "File" menu, or drop it on the window.
2. Press **F7** to run the analysis. It creates the views, and reads the text of the file at the same time. The text is in the "Text and Metadata" tab.

| Shortcut | Action |
|---|---|
| Ctrl+O | Open a file |
| Ctrl+L | Open a link |
| Ctrl+V | Open what is in the clipboard |
| F7 | Run the analysis (the views and the text) |
| F12 | About the program |

Large images need more memory. For example, an image of 12 megapixels needs about 120 MB, or 250 MB with 16 bits for each color. Each view that you open needs up to 50 MB more, until you close it.

## Build and run

You need Java 21 and Maven.

1. Run `mvn install` in [AeonPojoBindingLib](https://github.com/ECartman/AeonPojoBindingLib) and in [AeonEdUtils](https://github.com/ECartman/AeonEdUtils). The `pom.xml` of this project has the versions that it needs.
2. Run `mvn package` in this project. It creates two files in `target`. The one that ends with `jar-with-dependencies.jar` has everything inside, so you can copy it and run it alone:

```
java -jar StegsolvePlus-0.7.8-jar-with-dependencies.jar
```

The program creates a `Logs` folder where you run it.

## Libraries

The program uses these libraries:

| Library | What it does here | License |
|---|---|---|
| [AeonEdUtils](https://github.com/ECartman/AeonEdUtils) 2.2 | Downloads, drag and drop, logs, settings, and the texts inside the data | MPL 2.0 |
| [AeonPojoBindingLib](https://github.com/ECartman/AeonPojoBindingLib) 2.0.1 | Connects the data with the window | MPL 2.0 |
| [Metadata Extractor](https://github.com/drewnoakes/metadata-extractor) 2.22.0, by Drew Noakes | Reads the metadata of the images | Apache 2.0 |
| [Radiance](https://github.com/kirill-grouchnikov/radiance) 9.0.0, by Kirill Grouchnikov | The look of the window | BSD 3-Clause |
| [TwelveMonkeys ImageIO](https://github.com/haraldk/TwelveMonkeys) 3.15.3, by Harald Kuhr | Reads the WebP images | BSD 3-Clause |
| [Apache Commons Text](https://commons.apache.org/proper/commons-text/) 1.15.0 | Works with text | Apache 2.0 |

These libraries bring three more: [Apache Commons Lang](https://commons.apache.org/proper/commons-lang/) 3.20.0 (Apache 2.0), [Ephemeral](https://github.com/kirill-grouchnikov/ephemeral) 2.0.0 (Apache 2.0) and [Adobe XMP Core](https://central.sonatype.com/artifact/com.adobe.xmp/xmpcore/6.1.11) 6.1.11 (BSD 3-Clause). The tests use [JUnit 6](https://junit.org/) (EPL 2.0), which is not part of the program.

## Where the idea comes from

The idea was inspired by **Stegsolve**, the tool by Caesum. I studied what that tool does, but this project does not copy any of its code: everything stegsolveplus does is my own implementation.

## License

Copyright © 2008-2027 Eduardo Vindas Cordoba.

This program is under the [Mozilla Public License 2.0](LICENSE). In short: you can use it in any program, also in closed and commercial ones. If you distribute changed versions of these files, you must share the source code of those files under the same license. The [libraries](#libraries) it uses, and some of its icons, have their own licenses.

Copies published before this license change are under the GPL-2.0.

### Pictures in this page

- The tree and the cat: ["Steganography original"](https://commons.wikimedia.org/wiki/File:Steganography_original.png) by Cyp, under [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0/). The three screenshots that show them are under the same license.
- The ship: from a steganography challenge.
