package org.dashjoin.util;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.TreeSet;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class ClasspathResourcesTest {

  @TempDir
  Path tmp;

  @Test
  public void testDirectoryAndJar() throws Exception {
    Path dir = tmp.resolve("classes");
    write(dir.resolve("model/page/Home.json"));
    write(dir.resolve("model/page/sub/Nested.json"));
    write(dir.resolve("model/page/readme.txt"));
    write(dir.resolve("model/widget/w.json"));
    write(dir.resolve("other/page/x.json"));

    Path jar = tmp.resolve("lib.jar");
    try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar))) {
      for (String name : new String[] {"model/", "model/page/", "model/page/Jar.json",
          "model/widget/", "model/widget/j.json", "modelx/", "modelx/no.json"}) {
        out.putNextEntry(new JarEntry(name));
        out.closeEntry();
      }
    }

    try (URLClassLoader cl =
        new URLClassLoader(new URL[] {dir.toUri().toURL(), jar.toUri().toURL()}, null)) {
      Assertions.assertEquals(
          new TreeSet<>(Arrays.asList("model/page/Home.json", "model/page/Jar.json",
              "model/page/sub/Nested.json")),
          ClasspathResources.list(cl, "model/page", ".json"));

      Assertions.assertEquals(
          new TreeSet<>(Arrays.asList("model/page/Home.json", "model/page/Jar.json",
              "model/page/sub/Nested.json", "model/widget/j.json", "model/widget/w.json")),
          ClasspathResources.list(cl, "model", ".json"));

      Assertions.assertEquals(new TreeSet<>(Arrays.asList("model/page/readme.txt")),
          ClasspathResources.list(cl, "model", ".txt"));

      Assertions.assertTrue(ClasspathResources.list(cl, "missing", ".json").isEmpty());
    }
  }

  @Test
  public void testOwnClasspath() {
    // dashjoin-core ships model/page/*.json
    Assertions.assertFalse(ClasspathResources.list("model/page", ".json").isEmpty());
  }

  @Test
  public void testContextClassLoaderSeesNothing() throws Exception {
    Thread thread = Thread.currentThread();
    ClassLoader before = thread.getContextClassLoader();
    try (URLClassLoader empty = new URLClassLoader(new URL[0], null)) {
      thread.setContextClassLoader(empty);
      // still found via the class loader of ClasspathResources
      Assertions.assertFalse(ClasspathResources.list("model/page", ".json").isEmpty());
    } finally {
      thread.setContextClassLoader(before);
    }
  }

  @Test
  public void testSymlinkedFolder() throws Exception {
    Path shared = tmp.resolve("shared");
    write(shared.resolve("Linked.json"));
    Path dir = tmp.resolve("classes");
    write(dir.resolve("model/page/Home.json"));
    try {
      Files.createSymbolicLink(dir.resolve("model/page/shared"), shared);
    } catch (UnsupportedOperationException | IOException e) {
      Assumptions.abort("symbolic links not supported: " + e);
    }
    try (URLClassLoader cl = new URLClassLoader(new URL[] {dir.toUri().toURL()}, null)) {
      Assertions.assertEquals(
          new TreeSet<>(Arrays.asList("model/page/Home.json", "model/page/shared/Linked.json")),
          ClasspathResources.list(cl, "model/page", ".json"));
    }
  }

  @Test
  public void testSymlinkLoop() throws Exception {
    Path dir = tmp.resolve("classes");
    write(dir.resolve("model/page/Home.json"));
    write(dir.resolve("model/page/sub/Nested.json"));
    try {
      // points back up: following it would recurse forever
      Files.createSymbolicLink(dir.resolve("model/page/sub/loop"), dir.resolve("model/page"));
    } catch (UnsupportedOperationException | IOException e) {
      Assumptions.abort("symbolic links not supported: " + e);
    }
    try (URLClassLoader cl = new URLClassLoader(new URL[] {dir.toUri().toURL()}, null)) {
      // the loop is skipped, the rest of the folder is still listed
      Assertions.assertEquals(
          new TreeSet<>(Arrays.asList("model/page/Home.json", "model/page/sub/Nested.json")),
          ClasspathResources.list(cl, "model/page", ".json"));
    }
  }

  @Test
  public void testUnencodedUrlAndBrokenEntry() throws Exception {
    Path dir = tmp.resolve("with space");
    write(dir.resolve("model/page/Home.json"));
    Path broken = tmp.resolve("broken.jar");
    Files.write(broken, "not a jar".getBytes());
    // URLs as a class loader might return them: a file URL with a raw space, and a corrupt jar
    URL unencoded = new URL("file:" + dir.resolve("model").toAbsolutePath().toString()
        .replace('\\', '/').replaceFirst("^(?=[A-Za-z]:)", "/"));
    URL corrupt = new URL("jar:" + broken.toUri() + "!/model");
    ClassLoader cl = new ClassLoader(null) {
      @Override
      public Enumeration<URL> getResources(String name) {
        return Collections.enumeration(List.of(corrupt, unencoded));
      }
    };
    Assertions.assertEquals(new TreeSet<>(Arrays.asList("model/page/Home.json")),
        ClasspathResources.list(cl, "model", ".json"));
  }

  static void write(Path file) throws Exception {
    Files.createDirectories(file.getParent());
    try (OutputStream out = Files.newOutputStream(file)) {
      out.write("{}".getBytes());
    }
  }
}
