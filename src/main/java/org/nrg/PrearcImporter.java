/*
 * PrearcImporter: org.nrg.PrearcImporter
 * XNAT http://www.xnat.org
 * Copyright (c) 2017, Washington University School of Medicine
 * All Rights Reserved
 *
 * Released under the Simplified BSD.
 */
package org.nrg;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileFilter;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;

import java.sql.SQLException;
import java.util.*;

import org.apache.commons.lang3.ArrayUtils;
import org.apache.tools.ant.BuildException;
import org.apache.tools.ant.Project;
import org.apache.tools.ant.taskdefs.BUnzip2;
import org.apache.tools.ant.taskdefs.Delete;
import org.apache.tools.ant.taskdefs.GUnzip;
import org.apache.tools.ant.taskdefs.Move;

import org.dom4j.Document;
import org.dom4j.DocumentException;
import org.dom4j.Element;
import org.dom4j.io.SAXReader;

import org.nrg.attr.Utils;
import org.nrg.dcm.xnat.AbstractConditionalAttrDef;
import org.nrg.dcm.xnat.ConditionalAttrDef;
import org.nrg.dcm.xnat.DICOMSessionBuilder;
import org.nrg.dcm.xnat.XnatAttrDef;
import org.nrg.ecat.Variable;
import org.nrg.ecat.xnat.PETSessionBuilder;
import org.nrg.framework.services.ContextService;
import org.nrg.resources.SupplementalResourceBuilderUtils;
import org.nrg.session.SessionBuilder.NoUniqueSessionException;
import org.nrg.framework.status.BasicStatusPublisher;
import org.nrg.framework.status.StatusListenerI;
import org.nrg.framework.status.LoggerStatusReporter;
import org.nrg.framework.status.StatusMessage;
import org.nrg.framework.status.StatusProducerI;

import org.nrg.xdat.XDAT;
import org.nrg.xnat.LabelAttrRuleBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.google.common.collect.Sets;

/**
 * Trawls through a directory tree to reorganize into a nice prearchive format
 * and build session XML for all contained data
 * @author Kevin A. Archie &lt;karchie@wustl.edu&gt;
 */
public final class PrearcImporter implements StatusProducerI,Runnable {
    private static final String IMA_FILE_REGEX = ".*\\.[iI][mM][aA]\\z";	// IMA files end in .ima
    private static final String XML_SUFFIX = ".xml";
    private static final String PET_SCAN_INDEX_PARAM = "xnat:petSessionData/scans/scan/ID";

    private static final FileFilter isFileFilter = new FileFilter() {
        public boolean accept(final File f) { return f.isFile(); }
    };

    private static final FileFilter isDirectoryFilter = new FileFilter() {
        public boolean accept(final File f) { return f.isDirectory(); }
    };

    private static final FileFilter isIMAFileFilter = new FileFilter() {
        public boolean accept(final File f) {
            return f.isFile() && f.getName().matches(IMA_FILE_REGEX);
        }
    };

    private final Logger logger = LoggerFactory.getLogger(PrearcImporter.class);
    private final BasicStatusPublisher publisher = new BasicStatusPublisher();
    private final StatusListenerI listener = new StatusListenerI() {
        public void notify(StatusMessage m) { publisher.publish(m); }
    };

    private final Set<File> sessions = Sets.newHashSet();

    private final String project;
    private final File root;
    private final Set<File> importFiles;
    private final File prearc;
    private final String[] imaBuildXMLCommand;
    private final String[] imaBuildXMLEnv;
    private final Map<String,Object> additionalValues = new LinkedHashMap<>();


    // Some fields have complicated rule sets for determining their values from DICOM data.
    public final XnatAttrDef subjectLabelAttrDef;
    public final XnatAttrDef sessionLabelAttrDef;

    /**
     * Builds an importer
     * @param project Name of the project to which these data should be assigned
     * @param toDir Destination directory for the reorganized data
     * @param fromDir Directory containing the data to be reorganized
     * @param files Files to be imported.  If null, import all files from fromDir;
     * 	if non-null but zero size, import no files.
     * @param buildXMLfromIMA External command to build session XML from directory containing IMA data
     * @param buildXMLfromIMAenv Environment variable settings (whitespace-separated) for build command
     */
    public PrearcImporter(final String project, final File toDir,
            final File fromDir, final File[] files,
            final String[] buildXMLfromIMA, final String[] buildXMLfromIMAenv) {
        if (!fromDir.isDirectory())
            throw new IllegalArgumentException("root (" + fromDir + ") must be a directory");
        this.project = project;
        this.prearc = toDir;
        this.root = fromDir;
        this.importFiles = Sets.newHashSet();
        if (null == files) {
            this.importFiles.add(root);
        } else {
            this.importFiles.addAll(Arrays.asList(files));
        }
        this.imaBuildXMLCommand = buildXMLfromIMA;
        this.imaBuildXMLEnv = buildXMLfromIMAenv;
        final Project antProject = new Project();
        antProject.setBaseDir(fromDir);

        this.subjectLabelAttrDef  = setLabelAttrDef(LabelAttrRuleBuilder.LabelType.SUBJECT);
        this.sessionLabelAttrDef  = setLabelAttrDef(LabelAttrRuleBuilder.LabelType.SESSION);
    }

    private ConditionalAttrDef setLabelAttrDef(LabelAttrRuleBuilder.LabelType type) {
        // NOTE: no ordering ensured for injected rules
        ContextService cs;
        try {
            cs = XDAT.getContextService();
        } catch (Exception e) {
            logger.error("Unable get context service, spring injection will be skipped", e);
            return new ConditionalAttrDef(type.getLabel(), type.getDefaultRules());
        }

        List<LabelAttrRuleBuilder> builders = null;
        try {
            Map<String, ? extends LabelAttrRuleBuilder> factoryMap = cs.getBeansOfType(type.getClazz());
            if (factoryMap != null) {
                builders = new ArrayList<>(factoryMap.values());
            }
        } catch (Exception e) {
            logger.error("Unable to retrieve injected LabelAttrRuleBuilder beans", e);
        }

        if (builders == null || builders.isEmpty()) {
            logger.trace("No LabelAttrRuleBuilder beans");
            return new ConditionalAttrDef(type.getLabel(), type.getDefaultRules());
        }

        List<AbstractConditionalAttrDef.Rule> injectedRules = new ArrayList<>();
        for (LabelAttrRuleBuilder ruleBuilder : builders) {
            injectedRules.addAll(ruleBuilder.getInjectedRules());
        }
        AbstractConditionalAttrDef.Rule[] allRules = ArrayUtils.addAll(injectedRules.toArray(new AbstractConditionalAttrDef.Rule[0]),
                type.getDefaultRules());
        return new ConditionalAttrDef(type.getLabel(), allRules);
    }

    /**
     * Builds an importer for all files in fromDir
     * @param project               Name of the project to which these data should be assigned
     * @param toDir                 Destination directory for the reorganized data
     * @param fromDir               Directory containing the data to be reorganized
     * @param buildXMLfromIMA       Strings for XML building from IMA files.
     * @param buildXMLfromIMAenv    Strings for XML building from IMA environment.
     */
    public PrearcImporter(final String project, final File toDir, final File fromDir,
            final String[] buildXMLfromIMA, final String[] buildXMLfromIMAenv) {
        this(project, toDir, fromDir, null, buildXMLfromIMA, buildXMLfromIMAenv);
    }

    /**
     * Builds an importer for all files in fromDir, without specifying environment variables for the external IMA XML
     * builder.
     * @param project            Name of the project to which these data should be assigned
     * @param toDir              The directory where files should be imported to.
     * @param fromDir            The directory where files should be imported from.
     * @param buildXMLfromIMA    Strings for the builder.
     */
    public PrearcImporter(final String project, final File toDir, final File fromDir, final String[] buildXMLfromIMA) {
        this(project, toDir, fromDir, null, buildXMLfromIMA, null);
    }

    /**
     * Provide additional parameters to the PrearcImporter before execution.
     * Parameters used:
     *   xnat:petSessionData/scans/scan/ID  (value = index of first scan, default 1)
     * all other map entries are quietly ignored.
     * @param values parameter map
     * @return A reference to the prearchive importer.
     */
    @SuppressWarnings("unused")
    public PrearcImporter setAdditionalValues(final Map<String,?> values) {
        additionalValues.putAll(values);
        return this;
    }

    static class UnpackDispatcher {
        private final Map<String,Unpacker> unpackers = Maps.newLinkedHashMap();

        public void add(final String suffix, final Unpacker unpacker) {
            unpackers.put(suffix, unpacker);
        }

        public boolean unpack(final File f, final File dest) {
            final String name = f.getName();
            for (Map.Entry<String,Unpacker> me : unpackers.entrySet()) {
                if (name.endsWith(me.getKey())) {
                    me.getValue().unpack(f, dest);
                    return true;
                }
            }
            return false;
        }

        @SuppressWarnings("unused")
        public boolean unpack(final File f) {
            return unpack(f, null);
        }
    }

    private File createTmpDir() {
        try {
            final File tmpDir = File.createTempFile("prearc-unpack", "");
            if (!tmpDir.delete()) {
                throw new IOException("unable to delete temp file");
            }
            if (!tmpDir.mkdir()) {
                throw new IOException("mkdir failed");
            }
            return tmpDir;
        } catch (IOException e) {
            logger.error("unable to create temporary directory for unpacking", e);
            publishFailure(root, "unable to open temporary directory for unpacking: " + e.getMessage());
            return null;
        }
    }

    /**
     * Reorganizes the indicated file tree
     */
    public void run() {
        publishStatus(root, "processing");

        final Project antProject = new Project();
        antProject.setBaseDir(root);

        final UnpackDispatcher ud = new UnpackDispatcher();
        ud.add(".tar", new Untarrer("none", antProject));
        ud.add(".tar.gz", new Untarrer("gzip", antProject));
        ud.add(".tgz", new Untarrer("gzip", antProject));
        ud.add(".tar.bz2", new Untarrer("bzip2", antProject));
        ud.add(".zip", new Unzipper());

        // compression suffixes without archiving must come after archive suffixes
        ud.add(".gz", new Uncompressor(new GUnzip(), antProject));
        // ud.add(".Z", new Uncompressor(new GUnzip(), antProject));	// doesn't work
        ud.add(".bz2", new Uncompressor(new BUnzip2(), antProject));

        assert root.isDirectory();	// already checked by setBaseDir() above

        final Queue<File> dirs = Lists.newLinkedList();
        dirs.addAll(importFiles);

        // First look (recursively) for archives; unarchive all and uncompress compressed files before moving on.
        final Collection<File> tmpDirs = Lists.newLinkedList();
        final File tmpDir = createTmpDir();
        if (tmpDir == null) {
            return;
        }
        tmpDirs.add(tmpDir);

        try {
            for (File dir = dirs.poll(); dir != null; dir = dirs.poll()) {
                // For all regular files, uncompress if compressed.
                // If the file is archived, extract into a temporary directory
                // and add it to the imports list.
                final File[] files = dir.isDirectory() ? dir.listFiles(isFileFilter) : new File[]{dir};
                if (files != null) {
                    for (final File file : files) {
                        logger.debug("checking inbox file " + file);
                        if (ud.unpack(file, tmpDir)) {
                            logger.debug("extracted and removed " + file);
                            file.delete();
                            dirs.add(tmpDir);
                            importFiles.add(tmpDir);
                            final File subTmpDir = createTmpDir();
                            if (subTmpDir == null) {
                                return;
                            }
                            tmpDirs.add(subTmpDir);
                        }
                    }
                }

                // Now add all subdirectories to the list and continue.
                if (dir.isDirectory()) {
                    final File[] contents = dir.listFiles(isDirectoryFilter);
                    if (contents != null) {
                        dirs.addAll(Arrays.asList(contents));
                    }
                }
            }
            assert dirs.isEmpty();

            final File[] sources = importFiles.toArray(new File[0]);

            // Now turn the DICOM and ECAT restructurers loose
            org.nrg.dcm.Restructurer dicom;
            try {
                dicom = new org.nrg.dcm.Restructurer(sources, prearc);
                dicom.addStatusListener(listener);
                dicom.run();
                sessions.addAll(dicom.getSessions());
            } catch (IOException e) {
                dicom = null;
                logger.warn("unable to run DICOM restructurer", e);
            }

            final org.nrg.ecat.Restructurer ecat = new org.nrg.ecat.Restructurer(sources, prearc, new Variable[] { Variable.PATIENT_ID }, "%1$s");
            ecat.addStatusListener(listener);
            if (additionalValues.containsKey(PET_SCAN_INDEX_PARAM)) {
                try {
                    ecat.setScanNumber(Integer.parseInt((String)additionalValues.get(PET_SCAN_INDEX_PARAM)));
                } catch (Throwable t) {
                    logger.error("unable to set initial scan index", t);
                }
            }
            ecat.run();
            sessions.addAll(ecat.getSessions());

            // Generate session XML for all DICOM/ECAT sessions we just moved to the prearchive.
            if (null != dicom) {
                for (final File sessionDir : dicom) {
                    publishStatus(sessionDir, "creating XML for DICOM session " + sessionDir.getName());
                    try {
                        try (DICOMSessionBuilder builder = new DICOMSessionBuilder(sessionDir,
                                new XnatAttrDef.Constant("project", project),
                                subjectLabelAttrDef, sessionLabelAttrDef)) {
                            SessionXMLBuilder.run(builder);
                        }
                        publishSuccess(sessionDir, "Done creating XML for DICOM session " + sessionDir.getName());
                    } catch (IOException e) {
                        logger.warn("unable to write session", e);
                        publishFailure(sessionDir, "Unable to write session: " + e.getMessage());
                    } catch (SQLException e) {
                        logger.warn("error extracting session metadata", e);
                        publishFailure(sessionDir, "Error extracting session metadata: " + e.getMessage());
                    } catch (NoUniqueSessionException e) {
                        logger.warn(sessionDir + " does not contain a single session", e);
                        publishFailure(sessionDir, e.getMessage());
                    }
                }
            }

            for (final File sessionDir : ecat) {	// all ECAT sessions are PET
                publishStatus(root, "creating XML for ECAT session " + sessionDir.getName());
                final Writer writer;
                try {
                    final File sessionXML = new File(sessionDir.getPath() + XML_SUFFIX);
                    final FileOutputStream fos = new FileOutputStream(sessionXML);
                    try {
                        fos.getChannel().lock();
                    } catch (IOException e) {
                        logger.error("Unable to obtain lock for session writer", e);
                    }
                    writer = new BufferedWriter(new OutputStreamWriter(fos));
                } catch (IOException e) {
                    publishFailure(sessionDir, "Unable to open session writer: " + e.getMessage());
                    continue;
                }
                final PETSessionBuilder builder = new PETSessionBuilder(sessionDir, writer, project);
                try {
                    SessionXMLBuilder.run(builder);
                } catch (IOException e) {
                    logger.warn("unable to write session", e);
                    publishFailure(sessionDir, "Unable to write session: " + e.getMessage());
                } catch (SQLException | NoUniqueSessionException e) {
                    throw new RuntimeException(e);	// can't happen
                }
            }


            // Finally, look for any straggling IMA files that can be assembled into sessions.
            assert dirs.isEmpty();
            dirs.addAll(importFiles);
            for (File dir = dirs.poll(); dir != null; dir = dirs.poll()) {
                if (!dir.isDirectory()) {
                    continue;
                }

                logger.debug("looking for IMA files in " + dir);

                final File[] imaFiles = dir.listFiles(isIMAFileFilter);
                if (imaFiles != null && imaFiles.length > 0) {
                    // This is an IMA data RAW directory; try to build a session XML.
                    logger.debug("trying to build IMA session for " + dir);
                    final File xmlFile = buildIMASessionXML(dir);
                    if (xmlFile != null) {
                        publishStatus(xmlFile, "found IMA study");

                        // Load the XML file into a document
                        final SAXReader reader = new SAXReader();
                        Document sessionXML;
                        try {
                            sessionXML = reader.read(xmlFile);
                        } catch (DocumentException e) {
                            publishFailure(xmlFile, e.getMessage());
                            continue;
                        }

                        final Element session = sessionXML.getRootElement();
                        final String id = session.attributeValue("ID");
                        publishStatus(xmlFile, "IMA study ID: " + id);

                        final File sessionDir = dir.getParentFile();
                        final File parent = sessionDir.getParentFile();
                        final File outdir = Utils.getUnique(prearc, id);

                        final Move move = new Move();
                        move.setProject(antProject);
                        move.setFile(sessionDir);
                        move.setTofile(outdir);
                        move.execute();
                        if (outdir.isDirectory()) {
                            // Rebuild the session XML in the prearchive location
                            if (buildIMASessionXML(new File(outdir, dir.getName())) != null) {
                                sessions.add(outdir);
                            } else {
                                publishFailure(sessionDir, "unable to rebuild session XML for prearchive");
                            }
                        } else {
                            publishFailure(sessionDir, "Unable to rename " + dir + " to " + outdir);
                        }

                        // If moving this directory left parent directories empty, delete them.
                        for (File p = parent; p != null; ) {
                            final String[] list = p.list();
                            if (list == null || 0 == list.length) {
                                final File empty = p;
                                p = p.getParentFile();
                                empty.delete();
                            } else {
                                p = p.getParentFile();
                            }
                        }
                        publishSuccess(xmlFile, "done processing IMA study " + id);
                    }
                } else {
                    // This isn't a data directory, so descend.
                    final File[] directories = dir.listFiles(isDirectoryFilter);
                    if (directories != null) {
                        dirs.addAll(Arrays.asList(directories));
                    }
                }
            }

            // look for plugin builders and pass them session xml and remaining temp dirs
            List<File> sessionXmls = new ArrayList<>();
            for (final File f : sessions) {
                final File xml = new File(f.getAbsolutePath() + ".xml");
                if (xml.exists()) {
                    sessionXmls.add(xml);
                }
            }

            publishStatus(root, "Adding supplemental resources");
            SupplementalResourceBuilderUtils.addSupplementalResourcesToXml(sessionXmls, importFiles);

            publishSuccess(this.root, "done");
        } finally {
            // Get rid of anything left in the temp directories.
            for (final File td : tmpDirs) {
                final Delete delete = new Delete();
                delete.setProject(antProject);
                delete.setDir(td);
                try {
                    delete.execute();
                } catch (BuildException e) {
                    logger.warn("Error cleaning up from import", e);
                }
            }
        }
    }

    /**
     * Call an external program to generate an XML session document from IMA files.
     * Note that the "dir" argument is the RAW directory; archiveIma must be called
     * with the parent of that directory.
     * @param rawdir directory containing raw IMA files
     * @return the XML session document, or null if the build failed
     */
    private File buildIMASessionXML(final File rawdir) {
        if (null == imaBuildXMLCommand) {
            publishFailure(rawdir, "No IMA session build command defined");
            return null;
        }

        final String sessionDirPath;
        try {
            sessionDirPath = rawdir.getCanonicalFile().getParent();
        } catch (IOException e) {
            publishFailure(rawdir, "Unable to get canonical path for " + rawdir + ": " + e.getMessage());
            return null;
        }

        final String[] command = new String[imaBuildXMLCommand.length+1];
        System.arraycopy(imaBuildXMLCommand, 0, command, 0, imaBuildXMLCommand.length);
        command[imaBuildXMLCommand.length] = sessionDirPath;
        publishStatus(rawdir, "building IMA session");

        try {
            final Process process = Runtime.getRuntime().exec(command, imaBuildXMLEnv);
            new Thread(new StreamConsumer(process.getInputStream(), rawdir)).start();
            new Thread(new StreamConsumer(process.getErrorStream(), rawdir)).start();
            process.waitFor();
        } catch (IOException e) {
            publishFailure(rawdir, e.getMessage());
            return null;
        } catch (InterruptedException e) {
            publishFailure(rawdir, e.getMessage());
            return null;
        }

        final File xmlFile = new File(sessionDirPath + XML_SUFFIX);
        if (xmlFile.isFile()) {
            publishSuccess(rawdir, "built IMA session XML");
            return xmlFile;
        } else {
            publishWarning(rawdir, "unable to build IMA session XML");
            return null;
        }
    }


    /**
     * @return Final (prearchive) location of each session directory found
     */
    public Collection<File> getSessions() { return sessions; }


    /* (non-Javadoc)
     * @see org.nrg.StatusPublisher#addStatusListener(org.nrg.StatusListener)
     */
    public void addStatusListener(final StatusListenerI l) {
        publisher.addStatusListener(l);
    }

    /* (non-Javadoc)
     * @see org.nrg.StatusPublisher#removeStatusListener(org.nrg.StatusListener)
     */
    public void removeStatusListener(final StatusListenerI l) {
        publisher.removeStatusListener(l);
    }

    private void publishStatus(final Object o, final String message) {
        publisher.publish(new StatusMessage(o, StatusMessage.Status.PROCESSING, message));
    }

    private void publishWarning(final Object o, final String message) {
        publisher.publish(new StatusMessage(o, StatusMessage.Status.WARNING, message));
    }

    private void publishFailure(final Object o, final String message) {
        publisher.publish(new StatusMessage(o, StatusMessage.Status.FAILED, message));
    }

    private void publishSuccess(final Object o, final String message) {
        publisher.publish(new StatusMessage(o, StatusMessage.Status.COMPLETED, message));
    }


    /**
     * Run the reorganizer using the given destination (first argument)
     * and source directories (all following arguments).
     * @param args pathnames of destination and source directories
     */
    public static void main(String[] args) {
        final String buildString = System.getProperty("ima2xml.cmd");
        final String[] buildXMLfromIMA = null == buildString ? new String[]{"echo", "No IMA build command defined for "} : buildString.split("\\s");
        final String envString = System.getProperty("ima2xml.env");
        final String[] buildXMLfromIMAEnv = null == envString ? null : envString.split("\\s");

        if (args.length < 2) {
            System.err.println("Usage: PrearcImporter <destination-dir> <source-dir-1> <project-name-1> [<source-dir-2> ...]");
            System.exit(-1);
        }
        final File newarc = new File(args[0]);
        for (int i = 1; i < args.length; i+=2) {
            final PrearcImporter pw = new PrearcImporter(args[i+1], newarc, new File(args[i]), buildXMLfromIMA, buildXMLfromIMAEnv);
            pw.addStatusListener(new LoggerStatusReporter(PrearcImporter.class));
            pw.run();
            System.out.println("Found sessions: " + pw.getSessions());
        }
    }
}
