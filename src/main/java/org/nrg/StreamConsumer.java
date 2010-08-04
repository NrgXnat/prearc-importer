/**
 * Copyright (c) 2007,2010 Washington University
 */
package org.nrg;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;

import org.nrg.status.BasicStatusPublisher;
import org.nrg.status.StatusListenerI;
import org.nrg.status.StatusMessage;
import org.nrg.status.StatusPublisherI;

/**
 * Consume a stream, writing its output to the debug log.
 * @author Kevin A. Archie <karchie@wustl.edu>
 */
public class StreamConsumer implements Runnable,StatusPublisherI {
	private final BasicStatusPublisher publisher = new BasicStatusPublisher();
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
	public void addStatusListener(final StatusListenerI l) {
		publisher.addStatusListener(l);
	}

	/* (non-Javadoc)
	 * @see org.nrg.StatusPublisher#removeStatusListener(org.nrg.StatusListener)
	 */
	public void removeStatusListener(final StatusListenerI l) {
		publisher.removeStatusListener(l);
	}
}