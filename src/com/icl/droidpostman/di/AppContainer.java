package com.icl.droidpostman.di;

import android.content.Context;
import com.icl.droidpostman.data.AndroidFileSource;
import com.icl.droidpostman.data.AndroidKeystoreCipher;
import com.icl.droidpostman.data.FileCollectionRepository;
import com.icl.droidpostman.data.FileEnvironmentRepository;
import com.icl.droidpostman.data.FileHistoryRepository;
import com.icl.droidpostman.data.GitHubUpdateChecker;
import com.icl.droidpostman.data.HttpUrlConnectionGateway;
import com.icl.droidpostman.data.InMemoryCookieJar;
import com.icl.droidpostman.data.JsonEnvironmentCodec;
import com.icl.droidpostman.data.PostmanCollectionCodec;
import com.icl.droidpostman.data.RequestDraftStore;
import com.icl.droidpostman.domain.gateway.CollectionCodec;
import com.icl.droidpostman.domain.gateway.CookieJar;
import com.icl.droidpostman.domain.gateway.EnvironmentCodec;
import com.icl.droidpostman.domain.gateway.SecretCipher;
import com.icl.droidpostman.domain.gateway.UpdateChecker;
import com.icl.droidpostman.domain.repository.CollectionRepository;
import com.icl.droidpostman.domain.repository.EnvironmentRepository;
import com.icl.droidpostman.domain.repository.HistoryRepository;
import com.icl.droidpostman.domain.usecase.CurlParser;
import com.icl.droidpostman.domain.usecase.ExportCurlUseCase;
import com.icl.droidpostman.domain.usecase.ImportCollectionUseCase;
import com.icl.droidpostman.domain.usecase.SendRequestUseCase;
import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Composition root: the only place that knows concrete implementations. */
public final class AppContainer {
    public final CollectionRepository collections;
    public final HistoryRepository history;
    public final EnvironmentRepository environments;
    public final RequestDraftStore drafts;
    public final CollectionCodec codec;
    public final EnvironmentCodec envCodec;
    public final CookieJar cookies;
    public final UpdateChecker updateChecker;
    public final SendRequestUseCase sendRequest;
    public final ExportCurlUseCase exportCurl;
    public final ImportCollectionUseCase importCollection;
    public final CurlParser curlParser;
    public final ExecutorService io = Executors.newFixedThreadPool(2);

    public AppContainer(Context context) {
        File dir = context.getFilesDir();
        SecretCipher cipher = new AndroidKeystoreCipher();
        collections = new FileCollectionRepository(dir, cipher);
        history = new FileHistoryRepository(dir, cipher);
        environments = new FileEnvironmentRepository(context, dir, cipher);
        drafts = new RequestDraftStore(context, cipher);
        codec = new PostmanCollectionCodec();
        envCodec = new JsonEnvironmentCodec();
        cookies = new InMemoryCookieJar();
        updateChecker = new GitHubUpdateChecker();
        sendRequest = new SendRequestUseCase(
                new HttpUrlConnectionGateway(new AndroidFileSource(context), cookies), history, environments);
        exportCurl = new ExportCurlUseCase(environments);
        importCollection = new ImportCollectionUseCase(codec, collections);
        curlParser = new CurlParser();
    }
}
