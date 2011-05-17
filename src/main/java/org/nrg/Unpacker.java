/**
 * Copyright (c) 2007,2010,2011 Washington University
 */
package org.nrg;

import java.io.File;

import org.nrg.status.BasicStatusPublisher;
import org.nrg.status.StatusListenerI;
import org.nrg.status.StatusMessage;
import org.nrg.status.StatusProducerI;
import org.nrg.status.StatusPublisherI;

/**
 * Base class for extracting compressed files and archives.
 * Includes support for StatusMessage status reporting.
 * @author Kevin A. Archie <karchie@wustl.edu>
 */
public abstract class Unpacker implements StatusProducerI {
    private final StatusPublisherI publisher;

    protected Unpacker(StatusPublisherI publisher) {
        this.publisher = publisher;
    }

    protected Unpacker() {
        this(new BasicStatusPublisher());
    }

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
    public void addStatusListener(final StatusListenerI l) {
        publisher.addStatusListener(l);
    }

    /* (non-Javadoc)
     * @see org.nrg.StatusPublisher#removeStatusListener(org.nrg.StatusListener)
     */
    public void removeStatusListener(final StatusListenerI l) {
        publisher.removeStatusListener(l);
    }

    protected final void publishStatus(final Object o, final CharSequence message) {
        publisher.publish(new StatusMessage(o, StatusMessage.Status.PROCESSING, message));
    }

    protected final void publishWarning(final Object o, final CharSequence message) {
        publisher.publish(new StatusMessage(o, StatusMessage.Status.WARNING, message));
    }

    protected final void publishFailure(final Object o, final CharSequence message) {
        publisher.publish(new StatusMessage(o, StatusMessage.Status.FAILED, message));
    }

    protected final void publishSuccess(final Object o, final String message) {
        publisher.publish(new StatusMessage(o, StatusMessage.Status.COMPLETED, message));
    }
}