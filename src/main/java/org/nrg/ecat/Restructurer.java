/**
 * $Id: Restructurer.java,v 1.8.4.3 2008/04/04 20:49:56 karchie Exp $
 * Copyright (c) 2007,2008 Washington University
 */
package org.nrg.ecat;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collection;
import java.util.Set;
import java.util.HashSet;
import java.util.Map;
import java.util.HashMap;

import org.apache.log4j.BasicConfigurator;
import org.apache.tools.ant.Project;
import org.apache.tools.ant.taskdefs.Move;

import org.nrg.AbstractRestructurer;
import org.nrg.StatusLogger;
import org.nrg.attr.Utils;

/**
 * Converts an arbitrary arrangement of ECAT files into a
 * directory structure we like.
 * @author Kevin A. Archie <karchie@npg.wustl.edu>
 *
 */
public final class Restructurer extends AbstractRestructurer {
  private final static String MULTIPLE_FILES = "(selected files)";
  private final static String MODALITY = "PET";

  private final Map<File,String> sessionDirs = new HashMap<File,String>();

  private final File[] infiles;
  private final File outdir;
  private final ECATVar[] sessionNameVars;
  private final String sessionNameFormat;
  private final Project project;
  
  /**
   * Converts an arbitrary arrangement of ECAT files into a directory structure we like.
   * Each session will be placed into its own directory, named after the session name.
   * The session name is constructed from the given ECAT variables, according to the
   * given name format.  The ith item in the format string is the ith ECAT variable
   * in the array.
   *
   * @param infiles ECAT files and directories containing ECAT files to be reorganized
   * @param outdir Directory into which reorganized files will be placed
   * @param sessionNameVars ECAT variables used to identify session
   * @param sessionNameFormat Format string for making session IDs from ECAT variables
   * @throws IOException
   */
  public Restructurer(final File[] infiles, final File outdir,
      final ECATVar[] sessionNameVars, final String sessionNameFormat) {
    if (sessionNameVars == null || sessionNameVars.length < 1)
      throw new IllegalArgumentException("must specify at least one session-defining ECAT variable");
    if (outdir.exists() && !outdir.isDirectory())
      throw new IllegalArgumentException(outdir + " is not a directory");

    this.infiles = infiles;
    this.outdir = outdir;
    this.sessionNameVars = sessionNameVars;
    this.sessionNameFormat = sessionNameFormat;
    project = new Project();
    project.setBaseDir(outdir);
  }
  
  public Restructurer(final File infile, final File outdir,
      final ECATVar[] sessionNameVars, final String sessionNameFormat) {
    this(new File[]{infile}, outdir, sessionNameVars, sessionNameFormat);
  }
  
  public void run() {
    if (0 == infiles.length)
      return;
    
    final Object masterObj = (1 == infiles.length) ? infiles[0] : MULTIPLE_FILES;
    publishStatus(masterObj, "looking for ECAT files");
    
    if (!outdir.exists())
      outdir.mkdirs();

    // Find all ECAT files in the indir and organize them by session
    final ECATSet eset = new ECATSet(infiles, Arrays.asList(sessionNameVars));
    final File[] ecatFiles = eset.getFiles();
    final Collection<Map<ECATVar,Object>>[] values = eset.getScans();
    final Map<String,Collection<File>> sessions = new HashMap<String,Collection<File>>();

    publishStatus(masterObj, "found " + ecatFiles.length + " ECAT files");

    ECATFILE: for (int i = 0; i < ecatFiles.length; i++) {
      // Verify that the session-defining variables have exactly one value in this file
      final Map<ECATVar,Set<Object>> sessionValues = new HashMap<ECATVar,Set<Object>>();
      for (final Map<ECATVar,Object> scanValues : values[i]) {
        for (final Map.Entry<ECATVar,Object> me : scanValues.entrySet()) {
          if (!sessionValues.containsKey(me.getKey()))
            sessionValues.put(me.getKey(), new HashSet<Object>());
          sessionValues.get(me.getKey()).add(me.getValue());
        }
      }
      for (final Map.Entry<ECATVar,Set<Object>> me : sessionValues.entrySet()) {
        if (me.getValue().size() > 1) {
          publishStatus(masterObj, "Skipping reorganization for " + ecatFiles[i].getPath());
          publishFailure(ecatFiles[i], ecatFiles[i].getName()
              + " has multiple values for session variable "
              + me.getKey() + ": " + me.getValue());
          continue ECATFILE;
        }
      }

      // Determine the session name for this file.
      final Object[] sessionValueArray = new Object[sessionNameVars.length];
      for (int j = 0; j < sessionNameVars.length; j++) {
        assert sessionValues.containsKey(sessionNameVars[j]);
        assert sessionValues.get(sessionNameVars[j]).size() == 1;
        sessionValueArray[j] = sessionValues.get(sessionNameVars[j]).toArray()[0];
      }
      final String session = String.format(sessionNameFormat, sessionValueArray);

      // Add this file to the appropriate session.
      if (!sessions.containsKey(session)) {
        sessions.put(session, new HashSet<File>());
        publishStatus(masterObj, "found ECAT session " + session);
      }
      sessions.get(session).add(ecatFiles[i]);
    }

    // Now create a directory for each session and move the files.
    for (final Map.Entry<String,Collection<File>> me : sessions.entrySet()) {
      // Construct a unique directory pathname for this study
      final File studyDir = Utils.getUnique(outdir, me.getKey());
      final File rawDir = new File(studyDir, "RAW");
      rawDir.mkdirs();
      if (!rawDir.isDirectory()) {
	publishFailure(studyDir, "Unable to create images directory " + rawDir);
	continue;
      }

      assert !sessionDirs.containsKey(studyDir);
      sessionDirs.put(studyDir, MODALITY);

      for (final File infile : me.getValue()) {
	// Construct a unique name for the file in the study directory.
	final File parent = infile.getParentFile();
	final File outfile = Utils.getUnique(rawDir, infile.getName(), ".v");     
	final Move moveTask = new Move();
	moveTask.setProject(project);
	moveTask.setFile(infile);
	moveTask.setTofile(outfile);
	moveTask.execute();
	if (!outfile.exists()) {
	  publishWarning(infiles, "Unable to rename " + infile + " to " + outfile);
	}

	// If moving this file left the parent directory empty, delete it.
	if (null != parent && parent.list().length == 0)
	  parent.delete();
      }
    }
    
    // Remove any remaining empty directories.
    pruneDirectoryTree(infiles);
    
    publishSuccess(masterObj, "done finding ECAT");
  }


  /**
   * Get the session directories created by the restructuring.
   * @return Collection of session directory Files
   */
  public Map<File,String> getSessionModality() {
    return new HashMap<File,String>(sessionDirs);
  }

  /**
   * Restructure using PATIENT_ID as the session identifier.
   * @param args First argument is the pathname of the destination directory;
   * successive arguments are pathnames to be restructured.
   */
  public static void main(final String[] args) throws IOException {
    BasicConfigurator.configure();

    final ECATVar[] sessionVars = { ECATVar.PATIENT_ID };
    final String sessionFormat = "%1$s";

    final File dest = new File(args[0]);
    for (int i = 1; i < args.length; i++) {
      final Restructurer r = new Restructurer(new File(args[i]), dest, sessionVars, sessionFormat);
      r.addStatusListener(new StatusLogger(Restructurer.class));
      r.run();
      System.out.println("Sessions found in " + args[i] + ": " + r.getSessionModality());
    }
  }
}
