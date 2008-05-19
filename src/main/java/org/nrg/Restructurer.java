/**
 * $Id: Restructurer.java,v 1.1.4.1 2008/01/07 19:40:10 karchie Exp $
 * Copyright (c) 2007,2008 Washington University
 */
package org.nrg;

import java.io.File;
import java.util.Map;

/**
 * @author Kevin A. Archie <karchie@npg.wustl.edu>
 */
public interface Restructurer extends StatusPublisher,Runnable,Iterable<Map.Entry<File,String>> {
  public Map<File,String> getSessionModality();
}
