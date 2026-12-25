package com.icl.droidpostman.presentation;

/** Abstraction over Android's Storage Access Framework for picking and saving files. */
interface FilePickerHost {
    interface OnFilePicked {
        void onPicked(String uri, String displayName);
    }

    interface OnTextRead {
        void onRead(String text);
    }

    void pickAttachment(OnFilePicked callback);

    void openJsonFile(OnTextRead callback);

    void saveFile(String suggestedName, String content, String mimeType);

    void saveBytes(String suggestedName, byte[] content, String mimeType);
}
