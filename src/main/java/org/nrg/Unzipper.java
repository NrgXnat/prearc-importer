/**
 * $Id: Unzipper.java,v 1.2 2007/04/05 15:22:29 karchie Exp $
 * Copyright (c) 2007 Washington University
 */
package org.nrg;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Unpacks zip files
 * @author Kevin A. Archie <karchie@npg.wustl.edu>
 */
public class Unzipper extends Unpacker {
  private final int BUF_SIZE = 2048;

  public final void unpack(final File zipfile, final File dest) {
    final FileInputStream fis;
    try {
      fis = new FileInputStream(zipfile);
    } catch (FileNotFoundException e) {
      publishFailure(zipfile, "unable to unpack: " + e.getMessage());
      return;
    }

    publishStatus(zipfile, "unzipping");

    final BufferedInputStream bis = new BufferedInputStream(fis);
    final ZipInputStream zis = new ZipInputStream(bis);
    try {
      unpack(zis, dest == null ? zipfile.getParentFile() : dest);
      publishSuccess(zipfile, "unzipped");
    } catch (IOException e) {
      publishFailure(zipfile, e.getMessage());
    }
    try {
      if (zis != null) zis.close();
      if (bis != null) bis.close();
      fis.close();
    } catch (IOException e) {}
  }

  /**
   * Unpacks from a stream.
   * @param zis input stream
   * @param dest destination directory (must be non-null)
   * @throws IOException
   */
  public final void unpack(final ZipInputStream zis, final File dest) throws IOException {
    dest.mkdirs();
    for (ZipEntry ze = zis.getNextEntry(); ze != null; ze = zis.getNextEntry()) {
      final File outfile = new File(dest, ze.getName());
      if (ze.isDirectory()) {
	outfile.mkdirs();
	continue;
      } else if (outfile.exists()) {
	publishWarning(outfile, "file exists, will not overwrite");
	continue;
      }

      FileOutputStream fos = null;
      BufferedOutputStream bos = null;
      try {
	outfile.getParentFile().mkdirs();
	fos = new FileOutputStream(outfile);
	bos = new BufferedOutputStream(fos);
	final byte[] buf = new byte[BUF_SIZE];
	int bytesRead;
	while ((bytesRead = zis.read(buf)) > 0) {
	  bos.write(buf, 0, bytesRead);
	}
      } catch (IOException e) {
	publishFailure(outfile, "unable to extract: " + e.getMessage());
      } finally {
	try {
	  if (bos != null) bos.close();
	  if (fos != null) fos.close();
	} catch (IOException e) {}
      }
    }
  }
}