/**
 * $Id: StatusListener.java,v 1.1 2007/03/29 19:20:12 karchie Exp $
 * Copyright (c) 2007 Washington University
 */
package org.nrg;

import java.util.EventListener;

/**
 * @author Kevin A. Archie <karchie@npg.wustl.edu>
 *
 */
public interface StatusListener extends EventListener {
  public void notify(StatusMessage message);
}
