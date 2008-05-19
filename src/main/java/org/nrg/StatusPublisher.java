/**
 * $Id: StatusPublisher.java,v 1.1 2007/03/29 19:20:12 karchie Exp $
 * Copyright (c) 2007 Washington University
 */
package org.nrg;

/**
 * @author Kevin A. Archie <karchie@npg.wustl.edu>
 *
 */
public interface StatusPublisher {
  public void addStatusListener(StatusListener l);
  public void removeStatusListener(StatusListener l);
}
