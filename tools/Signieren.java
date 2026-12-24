import com.android.apksig.*;
import java.io.*;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.*;

/** Signiert die APK mit v2 und v3 und prueft das Ergebnis. Aufruf: ein aus keystore alias, das Passwort steht in der Datei PASSWORTDATEI. */
public class Signieren {
    public static void main(String[] a) throws Exception {
        char[] pw = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(System.getenv("PASSWORTDATEI")))).trim().toCharArray();
        KeyStore k = KeyStore.getInstance("PKCS12");
        try (InputStream i = new FileInputStream(a[2])) { k.load(i, pw); }
        ApkSigner.SignerConfig c = new ApkSigner.SignerConfig.Builder("farbnacht", (PrivateKey) k.getKey(a[3], pw), Collections.singletonList((X509Certificate) k.getCertificate(a[3]))).build();
        new ApkSigner.Builder(Collections.singletonList(c)).setInputApk(new File(a[0])).setOutputApk(new File(a[1])).setV1SigningEnabled(false).setV2SigningEnabled(true).setV3SigningEnabled(true).setMinSdkVersion(29).build().sign();
        ApkVerifier.Result r = new ApkVerifier.Builder(new File(a[1])).build().verify();
        System.out.println("verifiziert=" + r.isVerified() + " v2=" + r.isVerifiedUsingV2Scheme() + " v3=" + r.isVerifiedUsingV3Scheme() + " Fehler=" + r.getErrors());
        if (!r.isVerified()) System.exit(1);
        StringBuilder h = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(r.getSignerCertificates().get(0).getEncoded())) h.append(String.format("%02X", b));
        System.out.println("zertifikat=" + h);
    }
}
