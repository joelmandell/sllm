package se.sllm.bench;
import android.app.*;
import android.os.Bundle;
import java.lang.Process;
import android.content.*;
import android.widget.*;
import java.io.*;
import java.util.*;
public class MainActivity extends Activity {
 TextView log; Button pick, run; File model; volatile Process process;
 void show(String s){runOnUiThread(()->log.setText(s));}
 public void onCreate(Bundle b){super.onCreate(b); LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(24,48,24,24);
 pick=new Button(this);pick.setText("Import GGUF model");l.addView(pick);run=new Button(this);run.setText("Run CPU benchmark");run.setEnabled(false);l.addView(run);
 Button stop=new Button(this);stop.setText("Stop");l.addView(stop);stop.setOnClickListener(v->{Process p=process;if(p!=null)p.destroy();});
 log=new TextView(this);log.setText("Select a small GGUF model. CPU baseline only; GPU/NPU not enabled.");ScrollView sc=new ScrollView(this);sc.addView(log);l.addView(sc,new LinearLayout.LayoutParams(-1,0,1));setContentView(l);
 pick.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,1);});
 run.setOnClickListener(v->{run.setEnabled(false);pick.setEnabled(false);new Thread(()->{try{
 String exe=getApplicationInfo().nativeLibraryDir+"/libbench.so";
 ProcessBuilder pb=new ProcessBuilder(exe,"-m",model.getAbsolutePath(),"-ngl","0","-p","128,512","-n","64","-r","3","-o","json");pb.redirectErrorStream(true);process=pb.start();StringBuilder out=new StringBuilder();try(BufferedReader reader=new BufferedReader(new InputStreamReader(process.getInputStream()))){String line;while((line=reader.readLine())!=null){out.append(line).append('\n');show(out.toString());}}int code=process.waitFor();show(out+"\nExit: "+code);
 }catch(Exception e){show(e.toString());}finally{process=null;runOnUiThread(()->{run.setEnabled(true);pick.setEnabled(true);});}}).start();});
 }
 protected void onActivityResult(int r,int c,Intent d){super.onActivityResult(r,c,d);if(r!=1||c!=RESULT_OK||d==null)return;pick.setEnabled(false);run.setEnabled(false);new Thread(()->{try{File tmp=new File(getFilesDir(),"model.tmp");try(InputStream in=getContentResolver().openInputStream(d.getData());OutputStream out=new FileOutputStream(tmp)){byte[] buf=new byte[1048576];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);}File target=new File(getFilesDir(),"model.gguf");if(!tmp.renameTo(target))throw new IOException("Model rename failed");model=target;show("Model ready: "+model.length()+" bytes");runOnUiThread(()->run.setEnabled(true));}catch(Exception e){show(e.toString());}finally{runOnUiThread(()->pick.setEnabled(true));}}).start();}
}
