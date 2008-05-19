/**
 * $Id: RestructurerTest.java,v 1.10.4.1 2008/01/07 19:41:14 karchie Exp $
 * Copyright (c) 2007,2008 Washington University
 */
package org.nrg.dcm;

import java.io.File;
import java.util.Map;

import org.apache.log4j.BasicConfigurator;

import org.apache.tools.ant.Project;
import org.apache.tools.ant.taskdefs.Copy;
import org.apache.tools.ant.taskdefs.Delete;
import org.apache.tools.ant.types.FileSet;

import static org.junit.Assert.*;

import org.junit.Test;

/**
 * @author Kevin A. Archie <karchie@npg.wustl.edu>
 *
 */
public class RestructurerTest {
  static {
    BasicConfigurator.configure();
  }
  
  private final static File testDataDir = new File("../test-data/dicom");
  private final static File niceDir = new File(testDataDir, "sample1");
  private final static File tmpDir = new File(System.getProperty("java.io.tmpdir"));

  private final Project antProject = new Project();
  
  public RestructurerTest() {
    antProject.setBaseDir(testDataDir);
  }
  
  /**
   * Test method for {@link org.nrg.dcm.Restructurer#Restructurer(java.io.File, java.io.File)}.
   */
  @Test
  public final void testRestructurer() {
    // Make a working copy of the data.
    final Copy copy = new Copy();
    copy.setProject(antProject);
    final FileSet fs = new FileSet();
    fs.setDir(niceDir);
    copy.addFileset(fs);
    final File copyDir = new File(niceDir.getPath() + "-copy");
    copy.setTodir(copyDir);
    copy.execute();

    final File o1 = new File(tmpDir, "r1");
    final Delete delete = new Delete();
    delete.setProject(antProject);
    delete.setDir(o1);
    delete.execute();
    
    assertFalse(o1.exists());
    final Restructurer r1 = new Restructurer(copyDir, o1);
    r1.run();
    final String[] remaining = copyDir.list();
    assertNull(remaining);	// if this fails, verify that the original directory contained only DICOM.
    copyDir.delete();
    assertFalse(copyDir.exists());	// should have moved all files
    
    // check for exactly one session directory
    assertEquals(1, o1.list().length);
    System.out.println("Session directory: " + o1.list()[0]);
    final File sessionDir = new File(o1, "Sample_ID_1_MR");
    assertTrue(sessionDir.isDirectory());
    final File rawDir = new File(sessionDir, "RAW");
    assertTrue(rawDir.isDirectory());
    assertEquals(528, rawDir.list().length);
    
    assertNotNull(r1);
    assertEquals(1, r1.getSessionModality().size());
    for (final Map.Entry<File,String> sme : r1) {
      final File studyDir = sme.getKey();
      assertEquals(o1, studyDir.getParentFile());
    }
    
    delete.setDir(o1);
    delete.execute();
  }

  /**
   * Test method for {@link org.nrg.dcm.Restructurer#iterator()}.
   */
  @Test
  public final void testIterator() {
    // fail("Not yet implemented"); // TODO
  }

}
