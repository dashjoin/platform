package org.dashjoin.util;

import java.io.File;
import java.io.IOException;
import java.net.JarURLConnection;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.FileVisitOption;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Lists the resources below a folder of the classpath, e.g. all model/page/*.json files of the
 * application and the jars it depends on. Handles folders on disk (dev mode, tests) and inside jars
 * (packaged app). Does not work in a native image, where resources have no folder structure.
 */
public class ClasspathResources {

  private static final Logger logger = Logger.getLogger(ClasspathResources.class.getName());

  /**
   * Searches the thread's context class loader and the class loader of this class (like the
   * reflections library did), so the result does not depend on the calling thread.
   *
   * @param folder classpath folder, e.g. "model" or "model/page" (no leading or trailing slash)
   * @param suffix only return resources whose name ends with this, e.g. ".json"
   * @return resource names relative to the classpath root, e.g. "model/page/Home.json". A HashSet,
   *         like the reflections library returned, since callers depend on its iteration order
   */
  public static Set<String> list(String folder, String suffix) {
    return list(classLoaders(), folder, suffix);
  }

  /**
   * like list(folder, suffix), searching the given class loader
   */
  public static Set<String> list(ClassLoader cl, String folder, String suffix) {
    return list(List.of(cl), folder, suffix);
  }

  static Set<String> list(List<ClassLoader> classLoaders, String folder, String suffix) {
    // the same folder can be visible through several class loaders
    Set<URL> roots = new LinkedHashSet<>();
    for (ClassLoader cl : classLoaders)
      try {
        Enumeration<URL> urls = cl.getResources(folder);
        while (urls.hasMoreElements())
          roots.add(urls.nextElement());
      } catch (IOException e) {
        logger.log(Level.WARNING, "Cannot search " + cl + " for " + folder, e);
      }

    Set<String> res = new HashSet<>();
    for (URL url : roots)
      // a broken entry must not hide the resources of all others
      try {
        switch (url.getProtocol()) {
          case "file":
            listDirectory(toPath(url), folder, suffix, res);
            break;
          case "jar":
            listJar(url, folder, suffix, res);
            break;
          default:
            logger.warning("Cannot list resources of " + url);
        }
      } catch (IOException | RuntimeException e) {
        logger.log(Level.WARNING, "Cannot list resources of " + url, e);
      }
    return res;
  }

  static List<ClassLoader> classLoaders() {
    List<ClassLoader> res = new ArrayList<>();
    ClassLoader context = Thread.currentThread().getContextClassLoader();
    if (context != null)
      res.add(context);
    ClassLoader own = ClasspathResources.class.getClassLoader();
    if (own != null && own != context)
      res.add(own);
    return res;
  }

  /**
   * file URLs from some class loaders are not URI encoded (e.g. contain spaces). Such a URL holds
   * the raw path, which must not be decoded (a + would become a space)
   */
  static Path toPath(URL url) {
    try {
      return Paths.get(url.toURI());
    } catch (URISyntaxException | IllegalArgumentException e) {
      return new File(url.getPath()).toPath();
    }
  }

  static void listDirectory(Path dir, String folder, String suffix, Set<String> res)
      throws IOException {
    if (!Files.isDirectory(dir))
      return;
    // follow symlinked folders. A symlink loop or an unreadable entry only skips that entry
    Files.walkFileTree(dir, EnumSet.of(FileVisitOption.FOLLOW_LINKS), Integer.MAX_VALUE,
        new SimpleFileVisitor<Path>() {
          @Override
          public FileVisitResult visitFile(Path f, BasicFileAttributes attrs) {
            if (attrs.isRegularFile()) {
              String name = folder + "/" + dir.relativize(f).toString().replace('\\', '/');
              if (name.endsWith(suffix))
                res.add(name);
            }
            return FileVisitResult.CONTINUE;
          }

          @Override
          public FileVisitResult visitFileFailed(Path f, IOException e) {
            logger.warning("Cannot list resources in " + f + ": " + e);
            return FileVisitResult.CONTINUE;
          }
        });
  }

  static void listJar(URL url, String folder, String suffix, Set<String> res)
      throws IOException {
    JarURLConnection con = (JarURLConnection) url.openConnection();
    // do not cache: a cached JarFile stays open and locks the jar on Windows
    con.setUseCaches(false);
    String prefix = folder + "/";
    try (JarFile jar = con.getJarFile()) {
      Enumeration<JarEntry> entries = jar.entries();
      while (entries.hasMoreElements()) {
        JarEntry e = entries.nextElement();
        if (!e.isDirectory() && e.getName().startsWith(prefix) && e.getName().endsWith(suffix))
          res.add(e.getName());
      }
    }
  }
}
