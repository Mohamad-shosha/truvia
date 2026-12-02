package com.nextrisk.support;

/** Value types of the Support Center. */
public final class SupportEntities {

    private SupportEntities() {
    }

    public enum Channel { TICKET, EMAIL, CHAT }

    public enum Status { OPEN, ANSWERED, CLOSED }
}
