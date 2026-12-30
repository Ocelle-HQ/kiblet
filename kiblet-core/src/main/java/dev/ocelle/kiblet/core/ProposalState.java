// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

/**
 * How a proposal stands, as its project sees it. {@code WAITING} can also mean that a public project is not told of a
 * yes. {@code ENDED} is everything that is none of the others, without a reason.
 */
public enum ProposalState { WAITING, APPROVED, REJECTED, ENDED }
