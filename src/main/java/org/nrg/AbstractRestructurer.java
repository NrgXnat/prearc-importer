/*
 * PrearcImporter: org.nrg.AbstractRestructurer
 * XNAT http://www.xnat.org
 * Copyright (c) 2016, Washington University School of Medicine
 * All Rights Reserved
 *
 * Released under the Simplified BSD.
 */
package org.nrg;

import org.nrg.status.BasicStatusPublisher;
import org.nrg.status.StatusListenerI;
import org.nrg.status.StatusMessage;

import java.io.File;
import java.util.*;

/**
 * @author Kevin A. Archie &lt;karchie@wustl.edu&gt;
 */
public abstract class AbstractRestructurer implements Restructurer {
    private final BasicStatusPublisher publisher;

    protected AbstractRestructurer(final BasicStatusPublisher publisher) {
        this.publisher = publisher;
    }

    protected AbstractRestructurer() {
        this(new BasicStatusPublisher());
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

    protected final void publishSuccess(final Object o, final CharSequence message) {
        publisher.publish(new StatusMessage(o, StatusMessage.Status.COMPLETED, message));
    }

    /*
     * (non-Javadoc)
     * @see org.nrg.status.StatusProducerI#addStatusListener(org.nrg.status.StatusListenerI)
     */
    public final void addStatusListener(final StatusListenerI l) {
        publisher.addStatusListener(l);
    }

    /*
     * (non-Javadoc)
     * @see org.nrg.status.StatusProducerI#removeStatusListener(org.nrg.status.StatusListenerI)
     */
    public final void removeStatusListener(final StatusListenerI l) {
        publisher.removeStatusListener(l);
    }

    /*
     * (non-Javadoc)
     * @see java.lang.Iterable#iterator()
     */
    public final Iterator<File> iterator() {
        return getSessions().iterator();
    }

    /**
     * Walk through the directory trees starting at roots.  Remove all empty
     * directories, so that if the tree contains no regular files, all the
     * directories (including root) will be removed.
     *
     * @param roots Root directories of tree to be pruned
     * @return The pruned directories.
     */
    public static Collection<File> pruneDirectoryTree(final Collection<File> roots) {
        final Collection<File> processed = new HashSet<>();
        final Collection<File> remaining = new LinkedList<>();

        final Stack<File> stack = new Stack<>();
        for (final File root : roots) {
            stack.push(root);
        }

        while (!stack.empty()) {
            final File dir = stack.peek();
            if (dir.isDirectory()) {
                final File[] files = dir.listFiles();
                if (files == null || files.length == 0) {
                    // Directory is empty: delete it and move on.
                    dir.delete();
                } else {
                    for (final File f : files) {
                        // Directory has some contents; if any of them are subdirectories,
                        // push them onto the stack.
                        if (f.isDirectory() && !processed.contains(dir)) {
                            stack.push(f);
                        } else {
                            remaining.add(f);
                        }
                    }
                }

                // If no subfolders were added to the stack, we're done with this directory.
                if (dir.equals(stack.peek())) {
                    stack.pop();
                }
            } else {
                remaining.add(dir);
                stack.pop();
            }

            processed.add(dir);
        }
        return remaining;
    }

    /**
     * Walk through the directory trees starting at roots.  Remove all empty
     * directories, so that if the tree contains no regular files, all the
     * directories (including root) will be removed.
     *
     * @param roots Root directories of tree to be pruned
     * @return The pruned directories.
     */
    public static Collection<File> pruneDirectoryTree(final File... roots) {
        return pruneDirectoryTree(Arrays.asList(roots));
    }
}
