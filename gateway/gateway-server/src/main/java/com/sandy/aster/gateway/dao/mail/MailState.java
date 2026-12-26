package com.sandy.aster.gateway.dao.mail;

/** SENT means that the mail server took it, not that it has arrived. */
public enum MailState { QUEUED, SENDING, SENT, FAILED }
