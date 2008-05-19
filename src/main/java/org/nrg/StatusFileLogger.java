/**
 * $Id: StatusFileLogger.java,v 1.2 2007/04/13 18:03:13 karchie Exp $
 * Copyright (c) 2007 Washington University
 */
package org.nrg;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Calendar;

/**
 * @author Kevin A. Archie <karchie@npg.wustl.edu>
 *
 */
public final class StatusFileLogger implements StatusListener {
  private final static String LINE_SEPARATOR = System.getProperty("line.separator");
  private final SimpleDateFormat sdf = new SimpleDateFormat("yyMMdd:hh:mm:ss");
  private final File outfile;
  private final StringBuffer sb = new StringBuffer();

  public StatusFileLogger(final File out) {
    outfile = out;
  }

  public void notify(final StatusMessage m) {
    sb.append(sdf.format(Calendar.getInstance().getTime())
	+ " " + m.getStatus() + ": "
	+ m.getSource() + " - " + m.getMessage()
	+ LINE_SEPARATOR);
  }
  
  public void write() throws IOException {
    FileWriter fw = null;
    try {
      fw = new FileWriter(outfile);
      fw.write(sb.toString());
      fw.write(LINE_SEPARATOR);
    } finally {
      try { if (fw != null) fw.close(); } catch (IOException e) {}
    }
  }
}