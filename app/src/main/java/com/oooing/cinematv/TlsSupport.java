package com.oooing.cinematv;

import android.content.Context;
import android.os.Build;
import java.io.InputStream;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import javax.net.ssl.*;
import okhttp3.OkHttpClient;

/** Android 6 predates these roots. Keep platform trust and add published CA roots. */
final class TlsSupport {
    static void configure(Context context,OkHttpClient.Builder builder) {
        if(Build.VERSION.SDK_INT>=26)return;
        try {
            TrustManagerFactory platform=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            platform.init((KeyStore)null);
            KeyStore trust=KeyStore.getInstance(KeyStore.getDefaultType());trust.load(null,null);
            int index=0;
            for(TrustManager manager:platform.getTrustManagers())if(manager instanceof X509TrustManager)
                for(X509Certificate cert:((X509TrustManager)manager).getAcceptedIssuers())trust.setCertificateEntry("system-"+(index++),cert);
            CertificateFactory factory=CertificateFactory.getInstance("X.509");
            for(int resource:new int[]{R.raw.isrg_root_x1,R.raw.isrg_root_x2,R.raw.sectigo_e46})
                try(InputStream stream=context.getResources().openRawResource(resource)){trust.setCertificateEntry("bundled-"+resource,factory.generateCertificate(stream));}
            TrustManagerFactory verified=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());verified.init(trust);
            X509TrustManager manager=(X509TrustManager)verified.getTrustManagers()[0];
            SSLContext tls=SSLContext.getInstance("TLS");tls.init(null,new TrustManager[]{manager},null);
            builder.sslSocketFactory(tls.getSocketFactory(),manager);
        }catch(Exception e){throw new IllegalStateException("无法初始化网站安全连接",e);}
    }
}
