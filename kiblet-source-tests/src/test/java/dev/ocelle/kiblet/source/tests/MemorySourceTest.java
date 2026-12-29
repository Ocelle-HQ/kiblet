// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.tests;

class MemorySourceTest extends SourceContract {

    static final Limits LIMITS = new Limits(10, 100, 250);

    @Override
    protected Repository newRepository() {
        return new MemorySource(LIMITS);
    }

    @Override
    protected Limits limits() {
        return LIMITS;
    }
}
