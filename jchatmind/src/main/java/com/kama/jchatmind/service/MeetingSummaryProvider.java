package com.kama.jchatmind.service;

public interface MeetingSummaryProvider {

    String generateSummary(String title, String transcriptText, String language);
}
