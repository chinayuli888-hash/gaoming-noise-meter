package cn.gaoming.noisemeter;

import org.json.JSONException;
import org.json.JSONObject;
import javax.net.ssl.HttpsURLConnection;
import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.*;

final class ReleaseCheck {
    private static final String REPOSITORY="chinayuli888-hash/gaoming-noise-meter";
    static final String PAGE="https://github.com/"+REPOSITORY+"/releases/latest";
    private static final String TAG_PREFIX="https://github.com/"+REPOSITORY+"/releases/tag/";
    private static final Pattern VERSION=Pattern.compile("v?([0-9]{1,8})\\.([0-9]{1,8})\\.([0-9]{1,8})");

    static int compare(String left,String right) throws IOException {
        Matcher a=VERSION.matcher(left),b=VERSION.matcher(right);
        if(!a.matches() || !b.matches()) throw new IOException("无法识别版本号");
        for(int i=1;i<=3;i++) {
            int result=Integer.compare(Integer.parseInt(a.group(i)),Integer.parseInt(b.group(i)));
            if(result!=0) return result;
        }
        return 0;
    }
    private static HttpsURLConnection connect(String address) throws IOException {
        HttpsURLConnection connection=(HttpsURLConnection)new URL(address).openConnection();
        connection.setConnectTimeout(4500);
        connection.setReadTimeout(6500);
        connection.setInstanceFollowRedirects(false);
        connection.setUseCaches(false);
        connection.setRequestProperty("User-Agent","GaomingNoiseMeter-Android");
        return connection;
    }
    static String latest() throws IOException {
        try {
            return latestFromApi();
        } catch(IOException | JSONException unavailable) {
            HttpsURLConnection connection=connect(PAGE);
            try {
                connection.setRequestMethod("HEAD");
                int status=connection.getResponseCode();
                String location=connection.getHeaderField("Location");
                if(status<300 || status>399 || location==null) throw new IOException("无法获取发行版本");
                String target=new URL(new URL(PAGE),location).toExternalForm();
                if(!target.startsWith(TAG_PREFIX)) throw new IOException("未知发行地址");
                return target.substring(TAG_PREFIX.length());
            } finally { connection.disconnect(); }
        }
    }
    private static String latestFromApi() throws IOException,JSONException {
        HttpsURLConnection connection=connect("https://api.github.com/repos/"+REPOSITORY+"/releases/latest");
        try {
            connection.setRequestProperty("Accept","application/vnd.github+json");
            if(connection.getResponseCode()!=200) throw new IOException("无法读取发行信息");
            try(InputStream input=connection.getInputStream(); ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
                byte[] buffer=new byte[4096]; int n;
                while((n=input.read(buffer))!=-1) {
                    if(bytes.size()+n>262144) throw new IOException("发行信息异常");
                    bytes.write(buffer,0,n);
                }
                JSONObject release=new JSONObject(bytes.toString(StandardCharsets.UTF_8.name()));
                if(release.getBoolean("draft") || release.getBoolean("prerelease"))throw new IOException("尚无正式发行");
                return release.getString("tag_name");
            }
        } finally { connection.disconnect(); }
    }
}
