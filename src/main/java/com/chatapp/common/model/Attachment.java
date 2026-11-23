package com.chatapp.common.model;

public class Attachment {
    public long id;
    public long messageId;
    public String fileName;
    public String filePath;
    public long fileSize;
    public String mimeType;
    public int durationSec;

    public Attachment() {
    }

    public Attachment(long id, long messageId, String fileName, String filePath, long fileSize,
                      String mimeType, int durationSec) {
        this.id = id;
        this.messageId = messageId;
        this.fileName = fileName;
        this.filePath = filePath;
        this.fileSize = fileSize;
        this.mimeType = mimeType;
        this.durationSec = durationSec;
    }
}
