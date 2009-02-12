/**
 * Copyright (c) 2007-2009 Washington University
 */
package org.nrg;

import java.io.File;
import java.util.Collection;

/**
 * @author Kevin A. Archie <karchie@npg.wustl.edu>
 */
public interface Restructurer extends StatusPublisher,Runnable,Iterable<File> {
  public Collection<File> getSessions();
}
