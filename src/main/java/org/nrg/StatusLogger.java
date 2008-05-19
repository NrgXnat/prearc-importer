/**
 * $Id: StatusLogger.java,v 1.4.4.1 2008/01/09 16:47:12 karchie Exp $
 * Copyright (c) 2007 Washington University
 */
package org.nrg;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * @author Kevin A. Archie <karchie@npg.wustl.edu>
 *
 */
public final class StatusLogger implements StatusListener {
  private final Logger log;
  private StatusMessage lastMessage;
  
  public StatusLogger(final Class<?> source) {
    log = LoggerFactory.getLogger(source);
  }
  
  /* (non-Javadoc)
   * @see org.nrg.StatusListener#notify(org.nrg.StatusMessage)
   */
  public void notify(final StatusMessage message) {
    this.lastMessage = message;
    switch (message.getStatus()) {
    case PROCESSING:
    case COMPLETED:
      log.info(message.getSource() + ": " + message.getMessage());
      break;
    case WARNING:
      log.info(message.getSource() + ": " + message.getMessage());
      break;
    case FAILED:
      log.error(message.getSource() + ": " + message.getMessage());
      break;
    }
  }

  public StatusMessage getLastMessage() { return lastMessage; }
}
