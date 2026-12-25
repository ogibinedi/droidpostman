package com.icl.droidpostman.domain.usecase;

import com.icl.droidpostman.domain.gateway.CollectionCodec;
import com.icl.droidpostman.domain.model.RequestCollection;
import com.icl.droidpostman.domain.repository.CollectionRepository;
import java.io.IOException;

public final class ImportCollectionUseCase {
    private final CollectionCodec codec;
    private final CollectionRepository repo;

    public ImportCollectionUseCase(CollectionCodec codec, CollectionRepository repo) {
        this.codec = codec;
        this.repo = repo;
    }

    public RequestCollection execute(String text) throws IOException {
        RequestCollection c = codec.decode(text);
        repo.save(c);
        return c;
    }
}
