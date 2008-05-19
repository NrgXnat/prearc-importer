/**
 * $Id: StatusMessage.java,v 1.1 2007/03/29 19:20:12 karchie Exp $
 * Copyright (c) 2007 Washington University
 */
package org.nrg;

import java.util.EventObject;

/**
 * @author Kevin A. Archie <karchie@npg.wustl.edu>
 */
public class StatusMessage extends EventObject {
  private final static long serialVersionUID = 1L;
  public static enum Status { PROCESSING, WARNING, FAILED, COMPLETED };

  private final Status status;
  private final String message;
  
  public StatusMessage(final Object source, final Status status, final String message) {
    super(source);
    this.status = status;
    this.message = message;
  }
  
  public Status getStatus() { return status; }
  public String getMessage() { return message; }
}
