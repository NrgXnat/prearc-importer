/**
 * $Id: StreamConsumer.java,v 1.1 2007/03/30 17:41:18 karchie Exp $
 * Copyright (c) 2007 Washington University
 */
package org.nrg;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;

/**
 * Consume a stream, writing its output to the debug log.
 * @author Kevin A. Archie <karchie@npg.wustl.edu>
 */
public class StreamConsumer implements Runnable,StatusPublisher {
  private final ConcreteStatusPublisher publisher = new ConcreteStatusPublisher();
  private final BufferedReader reader;
  private final Object o;
  
  public StreamConsumer(final InputStream is, final Object o) {
    reader = new BufferedReader(new InputStreamReader(is));
    this.o = o;
  }
  
  public void run() {
    try {
      for (String line = reader.readLine(); line != null; line = reader.readLine())
        publisher.publish(new StatusMessage(o, StatusMessage.Status.PROCESSING, line));
   } catch (IOException e) {
      publisher.publish(new StatusMessage(o, StatusMessage.Status.WARNING, e.getMessage()));
    }
    try {
      reader.close();
    } catch (IOException e) {}
  }
  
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
}