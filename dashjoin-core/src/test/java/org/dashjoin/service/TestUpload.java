package org.dashjoin.service;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import org.jboss.resteasy.reactive.multipart.FileUpload;

/**
 * creates multipart file uploads for tests
 */
public class TestUpload {

  /**
   * file upload with the given client file name and content
   */
  public static FileUpload file(String fileName, InputStream content) throws IOException {
    File tmp = File.createTempFile("upload", ".tmp");
    tmp.deleteOnExit();
    if (content != null)
      try (content) {
        Files.copy(content, tmp.toPath(), StandardCopyOption.REPLACE_EXISTING);
      }
    FileUpload res = mock(FileUpload.class);
    when(res.name()).thenReturn("file");
    when(res.fileName()).thenReturn(fileName);
    when(res.uploadedFile()).thenReturn(tmp.toPath());
    when(res.filePath()).thenReturn(tmp.toPath());
    when(res.size()).thenReturn(tmp.length());
    return res;
  }

  /**
   * file upload with the given client file name and content
   */
  public static FileUpload file(String fileName, String content) throws IOException {
    return file(fileName, new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8)));
  }
}
