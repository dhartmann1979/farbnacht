import com.android.apksig.*;
import java.io.*;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.*;

/** Signiert die APK mit v2 und v3 und prueft das Ergebnis. Aufruf: ein aus keystore passwort alias */
public class Signieren {
    public static void main(String[] a) throws Exception {
        KeyStore k = KeyStore.getInstance("PKCS12");
        try (InputStream i = new FileInputStream(a[2])) { k.load(i, a[3].toCharArray()); }
        ApkSigner.SignerConfig c = new ApkSigner.SignerConfig.Builder("farbnacht", (PrivateKey) k.getKey(a[4], a[3].toCharArray()), Collections.singletonList((X509Certificate) k.getCertificate(a[4]))).build();
        new ApkSigner.Builder(Collections.singletonList(c)).setInputApk(new File(a[0])).setOutputApk(new File(a[1])).setV1SigningEnabled(false).setV2SigningEnabled(true).setV3SigningEnabled(true).setMinSdkVersion(29).build().sign();
        ApkVerifier.Result r = new ApkVerifier.Builder(new File(a[1])).build().verify();
        System.out.println("verifiziert=" + r.isVerified() + " v2=" + r.isVerifiedUsingV2Scheme() + " v3=" + r.isVerifiedUsingV3Scheme() + " Fehler=" + r.getErrors());
        if (!r.isVerified()) System.exit(1);
    }
}
