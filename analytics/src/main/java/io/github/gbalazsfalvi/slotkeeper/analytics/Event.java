package io.github.gbalazsfalvi.slotkeeper.analytics;

/**
 * One pseudonymous observation in a single member stream.
 *
 * @param time epoch seconds
 * @param kind transition or rejection code
 * @param reservation local correlation key
 * @param room scoped room key
 * @param slot room and start identity
 * @param count observations represented by a minute bucket
 */
public record Event(
    long time, String kind, String reservation, String room, String slot, int count) {}
