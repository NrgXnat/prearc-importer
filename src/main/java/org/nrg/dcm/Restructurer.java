/**
 * $Id: Restructurer.java,v 1.11.4.4 2008/04/04 20:49:56 karchie Exp $
 * Copyright (c) 2007,2008 Washington University
 */
package org.nrg.dcm;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.HashSet;

import org.apache.log4j.BasicConfigurator;
import org.apache.tools.ant.Project;
import org.apache.tools.ant.taskdefs.Move;
import org.dcm4che2.data.Tag;

import org.nrg.attr.Utils;
import org.nrg.AbstractRestructurer;
import org.nrg.StatusLogger;


/**
 * Converts an arbitrary directory structure of DICOM files
 * into a structure we like.
 * @author Kevin A. Archie <karchie@npg.wustl.edu>
 */
public final class Restructurer extends AbstractRestructurer {
  private final static String MULTIPLE_FILES = "(selected files)";
  private final static int[] patientSelectionKeys = { Tag.PatientID };
  private final static String defaultPatient = "patient";
  private final static int[] studyLabelKeys = { Tag.StudyID, Tag.StudyInstanceUID };
  private final static String defaultStudy = "study";

  private final Map<File,String> studyDirModalities = new HashMap<File,String>();

  private final File infiles[];
  private final File outdir;
  private final Project project;
  
  public Restructurer(final File[] infiles, final File outdir) {
    outdir.mkdirs();
    if (!outdir.isDirectory())
      throw new IllegalArgumentException(outdir + " is not a directory");

    this.infiles = infiles;
    this.outdir = outdir;
    project = new Project();
    project.setBaseDir(outdir);
  }
  
  public Restructurer(final File infile, final File outdir) {
    this(new File[]{infile}, outdir);
  }
  
  public void run() {
    if (0 == infiles.length)
      return;
    
    final Object masterObj = (1 == infiles.length) ? infiles[0] : MULTIPLE_FILES;
    publishStatus(masterObj, "looking for DICOM files");
    
    if (!outdir.exists())
      outdir.mkdirs();

    final DirectoryRecord.Factory drFactory = new DirectoryRecord.BasicFactory(DirectoryRecord.Template.PATIENT,
    		new DirectoryRecord.Template.Extended(DirectoryRecord.Template.STUDY, Tag.Modality),
    		DirectoryRecord.Template.SERIES,
    		DirectoryRecord.Template.INSTANCE);
    
    // Find all DICOM files in the indir and sort them by session
    // (this is almost equivalent to DICOM study, but see comments for SessionDirectoryRecordFactory)
    final FileSet fs;
    try {
      fs = new FileSet(infiles, null, drFactory, null);
    } catch (IOException e) {
      publishFailure(masterObj, e.getMessage());
      return;
    }
    publishStatus(masterObj, "found " + fs.size() + " DICOM files");
    
    for (final DirectoryRecord patient : fs.getPatientDirRecords()) {
      String patientLabel = getLabel(patient, patientSelectionKeys, defaultPatient);

      STUDIES: for (final DirectoryRecord study : patient.getLower()) {
	final String modality = study.getValue(Tag.Modality);
	final String studyLabel = getLabel(study, studyLabelKeys, defaultStudy) + "_" + modality;
	publishStatus(masterObj, "found DICOM patient " + patientLabel + " study " + studyLabel);

	final Collection<File> files = new HashSet<File>();
	for (final DirectoryRecord series : study.getLower()) {
	  for (final DirectoryRecord instance : series.getLower()) {
	    final String pathname = instance.getValue(Tag.ReferencedFileID);
	    if (pathname == null) {
	      publishWarning(masterObj, "no reference file found in " + instance);
	    } else {
	      files.add(new File(pathname));
	    }
	  }
	}

	// Construct a unique directory pathname for this study
	final String base = patientLabel + "_" + studyLabel;
	final File studyDir = Utils.getUnique(outdir, base);
	final File rawDir = new File(studyDir, "RAW");
	rawDir.mkdirs();
	if (!studyDir.isDirectory()) {
	  publishFailure(studyDir, "unable to create image directory " + rawDir.getPath());
	  continue STUDIES;
	}

	assert !studyDirModalities.containsKey(studyDir);
	studyDirModalities.put(studyDir, modality);

	for (final File infile : files) {
	  // Construct a unique name for the file in the study directory.
	  final File outfile = Utils.getUnique(rawDir, infile.getName());
	  final Move moveTask = new Move();
	  moveTask.setProject(project);
	  moveTask.setFile(infile);
	  moveTask.setTofile(outfile);
	  moveTask.execute();
	  if (!outfile.exists()) {
	    publishFailure(studyDir, "unable to rename " + infile + " to " + outfile);
	    continue STUDIES;
	  }
	}
      }
    }
    
    // Remove any remaining empty directory trees.
    pruneDirectoryTree(infiles);
    
    publishSuccess(infiles[0], "done finding DICOM");
  }

  /**
   * Look through the given attributes, in order, until we find one that could be a label
   * (i.e., a non-empty, non-null string).  If none works, use the default instead.
   * @param rec			DirectoryRecord for which a label is to built
   * @param tags		DICOM tags of the attributes from which a label may be built
   * @param defaultLabel	Text of the label if none of the attributes suffice
   * @return A text label identifying the entity represented by the DirectoryRecord.
   */
  private String getLabel(final DirectoryRecord rec, final int[] tags, final String defaultLabel) {
    for (final int tag : tags) {
      final String label = rec.getValue(tag);
      if (label != null && label.length() > 0)
	return label.replaceAll("[\\W]", "_");
    }
    return defaultLabel;
  }

  public Map<File,String> getSessionModality() {
    return new HashMap<File,String>(studyDirModalities);
  }

  /**
   * @param args First argument is the pathname of the destination directory;
   * successive arguments are pathnames to be restructured.
   */
  public static void main(final String[] args) throws IOException {
    BasicConfigurator.configure();

    final File dest = new File(args[0]);
    for (int i = 1; i < args.length; i++) {
      final Restructurer r = new Restructurer(new File(args[i]), dest);
      r.addStatusListener(new StatusLogger(Restructurer.class));
      r.run();
      System.out.println("Sessions found in " + args[i] + ": " + r.getSessionModality().keySet());
    }
  }

}
