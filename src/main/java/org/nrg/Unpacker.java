/**
 * $Id: Unpacker.java,v 1.2 2007/04/05 15:22:29 karchie Exp $
 * Copyright (c) 2007 Washington University
 */
package org.nrg;

import java.io.File;

/**
 * Base class for extracting compressed files and archives.
 * Includes support for StatusMessage status reporting.
 * @author Kevin A. Archie <karchie@npg.wustl.edu>
 */
public abstract class Unpacker implements StatusPublisher {
  private final ConcreteStatusPublisher publisher = new ConcreteStatusPublisher();
  
  /**
   * Unpacks the given file in-place
   * @param file
   */
  public void unpack(final File file) {
    unpack(file, null);
  }
  
  /**
   * Unpacks the given file to the destination directory, creating the
   * destination directory if necessary.  If dest==null, unpacks the file
   * in-place.
   * @param file
   * @param dest
   */
  public abstract void unpack(final File file, final File dest);
  
  /* (non-Javadoc)
   * @see org.nrg.StatusPublisher#addStatusListener(org.nrg.StatusListener)
   */
  public void addStatusListener(final StatusListener l) {
    publisher.addStatusListener(l);
  }

  /* (non-Javadoc)
   * @see org.nrg.StatusPublisher#removeStatusListener(org.nrg.StatusListener)
   */
  public void removeStatusListener(final StatusListener l) {
    publisher.removeStatusListener(l);
  }
  
  protected final void publishStatus(final Object o, final String message) {
    publisher.publish(new StatusMessage(o, StatusMessage.Status.PROCESSING, message));
  }

  protected final void publishWarning(final Object o, final String message) {
    publisher.publish(new StatusMessage(o, StatusMessage.Status.WARNING, message));
  }

  protected final void publishFailure(final Object o, final String message) {
    publisher.publish(new StatusMessage(o, StatusMessage.Status.FAILED, message));
  }

  protected final void publishSuccess(final Object o, final String message) {
    publisher.publish(new StatusMessage(o, StatusMessage.Status.COMPLETED, message));
  }
}