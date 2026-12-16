package com.kmerhosting.sdk;

/** An answer as it came, for files such as invoice PDFs. */
public record RawResponse(int status, String contentType, String requestId, byte[] body) {}
