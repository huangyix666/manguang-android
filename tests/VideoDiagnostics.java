package app.manguang.reader;
import java.net.*;
import java.io.*;
class VideoDiagnostics {
 public static void main(String[] args)throws Exception{
  Throwable[] errors={new UnknownHostException(),new SocketTimeoutException(),new javax.net.ssl.SSLHandshakeException(""),new ConnectException(),new IOException("HTTP 403"),new IOException("No list"),new NoClassDefFoundError()};
  String[] codes={"DNS","TIMEOUT","TLS","CONNECT","HTTP_403","NO_LIST","RUNTIME"};
  for(int i=0;i<errors.length;i++)if(!codes[i].equals(Video.diagnosis(errors[i])))throw new AssertionError(codes[i]);
  String[] routes={"/videos/cartoon","/videos_cosav","/movies"};
  for(int i=0;i<3;i++)if(!Video.resolve("section-"+i).endsWith(routes[i]))throw new AssertionError();
  if(Video.resolve("section-3")!=null)throw new AssertionError();
  System.out.println("7 diagnostics and 3 fallback routes OK");
 }
}

