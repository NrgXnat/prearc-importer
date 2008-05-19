/**
 * $Id: StatusQueue.java,v 1.2 2007/06/27 17:09:02 karchie Exp $
 * Copyright (c) 2007 Washington University
 */
package org.nrg;

import java.util.Collections;
import java.util.LinkedList;
import java.util.List;

/**
 * Collects StatusMessages into a queue (not quite a Queue) for later inspection.
 * @author Kevin A. Archie <karchie@npg.wustl.edu>
 */
public final class StatusQueue implements StatusListener {
  private final static String LINE_SEPARATOR = System.getProperty("line.separator");
  private final List<StatusMessage> messages = Collections.synchronizedList(new LinkedList<StatusMessage>());
  
  public void notify(final StatusMessage m) {
    messages.add(m);
  }

  public StatusMessage peek() {
    try {
      return messages.get(0);
    } catch (IndexOutOfBoundsException e) {
      return null;
    }
  }
  
  public StatusMessage poll() {
    try {
      return messages.remove(0);
    } catch (IndexOutOfBoundsException e) {
      return null;
    }
  }
  
  public StatusMessage remove() {
    return messages.remove(0);
  }
  
  
  @Override
  public String toString() {
    final StringBuilder sb = new StringBuilder("StatusQueue");
    if (messages.isEmpty()) {
      sb.append(" (no pending messages)");
    } else synchronized(messages) {
      for (final StatusMessage m : messages) {
	sb.append(m.getSource() + " " + m.getStatus() + ": " + m.getMessage());
	sb.append(LINE_SEPARATOR);
      }
    }
    return sb.toString();
  }
}
