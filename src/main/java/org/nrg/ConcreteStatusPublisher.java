/**
 * $Id: ConcreteStatusPublisher.java,v 1.1 2007/03/29 19:20:12 karchie Exp $
 * Copyright (c) 2007 Washington University
 */
package org.nrg;

import java.util.Set;
import java.util.LinkedHashSet;

/**
 * @author Kevin A. Archie <karchie@npg.wustl.edu>
 */
public class ConcreteStatusPublisher implements StatusPublisher {
  private final Set<StatusListener> listeners = new LinkedHashSet<StatusListener>();
  
  /* (non-Javadoc)
   * @see org.nrg.StatusPublisher#addStatusListener(org.nrg.StatusListener)
   */
  public final void addStatusListener(final StatusListener l) {
    listeners.add(l);
  }

  /* (non-Javadoc)
   * @see org.nrg.StatusPublisher#removeStatusListener(org.nrg.StatusListener)
   */
  public final void removeStatusListener(final StatusListener l) {
    listeners.remove(l);
  }

  /**
   * Send the given message to all registered listeners.
   * @param m StatusMessage to be sent
   */
  public final void publish(final StatusMessage m) {
    for (final StatusListener l : listeners)
      l.notify(m);
  }
}
