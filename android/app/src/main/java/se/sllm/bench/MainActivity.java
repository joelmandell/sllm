package se.sllm.bench;
import android.app.*;
import android.os.Bundle;
import java.lang.Process;
import android.content.*;
import android.widget.*;
import java.io.*;
import java.util.*;
public class MainActivity extends Activity {
 TextView log; Button pick, run, download; Spinner sizes, quants; volatile boolean cancelled; File model; volatile Process process;
 void show(String s){runOnUiThread(()->log.setText(s));}
 public void onCreate(Bundle b){super.onCreate(b); LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(24,48,24,24);
 sizes=new Spinner(this); sizes.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"0.5B","1.5B","3B","7B"}));l.addView(sizes);
 quants=new Spinner(this);quants.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Q4_K_M","Q5_K_M","Q8_0"}));l.addView(quants);
 download=new Button(this);download.setText("Download / select Qwen2.5 Instruct");l.addView(download);download.setOnClickListener(v->downloadModel());
 pick=new Button(this);pick.setText("Import GGUF model");l.addView(pick);run=new Button(this);run.setText("Run CPU benchmark");run.setEnabled(false);l.addView(run);
 Button stop=new Button(this);stop.setText("Stop");l.addView(stop);stop.setOnClickListener(v->{cancelled=true;Process p=process;if(p!=null)p.destroy();});
 log=new TextView(this);log.setText("Select a small GGUF model. CPU baseline only; GPU/NPU not enabled.");ScrollView sc=new ScrollView(this);sc.addView(log);l.addView(sc,new LinearLayout.LayoutParams(-1,0,1));setContentView(l);
 pick.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,1);});
 run.setOnClickListener(v->{run.setEnabled(false);pick.setEnabled(false);download.setEnabled(false);new Thread(()->{try{
 String exe=getApplicationInfo().nativeLibraryDir+"/libbench.so";
 ProcessBuilder pb=new ProcessBuilder(exe,"-m",model.getAbsolutePath(),"-ngl","0","-p","128,512","-n","64","-r","3","-o","json");pb.redirectErrorStream(true);process=pb.start();StringBuilder out=new StringBuilder();try(BufferedReader reader=new BufferedReader(new InputStreamReader(process.getInputStream()))){String line;while((line=reader.readLine())!=null){out.append(line).append('\n');show(out.toString());}}int code=process.waitFor();show(out+"\nExit: "+code);
 }catch(Exception e){show(e.toString());}finally{process=null;runOnUiThread(()->{run.setEnabled(true);pick.setEnabled(true);download.setEnabled(true);});}}).start();});
 }
 void downloadModel(){
 String size=sizes.getSelectedItem().toString(), quant=quants.getSelectedItem().toString();
 String name="qwen2.5-"+size.toLowerCase(java.util.Locale.ROOT)+"-instruct-"+quant.toLowerCase(java.util.Locale.ROOT)+".gguf";
 String url="https://huggingface.co/Qwen/Qwen2.5-"+size+"-Instruct-GGUF/resolve/main/"+name;
 File target=new File(getFilesDir(),name);
 if(target.isFile()&&target.length()>4){model=target;show("Cached model ready: "+name);run.setEnabled(true);return;}
 new AlertDialog.Builder(this).setTitle("Download "+size+" "+quant+"?").setMessage("Model files may use several GB of storage and data. Wi-Fi recommended.").setNegativeButton("Cancel",null).setPositiveButton("Download",(d,w)->{
 cancelled=false;download.setEnabled(false);pick.setEnabled(false);run.setEnabled(false);
 new Thread(()->{File tmp=new File(getFilesDir(),name+".part");java.net.HttpURLConnection conn=null;try{
 conn=(java.net.HttpURLConnection)new java.net.URL(url).openConnection();conn.setConnectTimeout(20000);conn.setReadTimeout(30000);conn.setInstanceFollowRedirects(true);
 if(conn.getResponseCode()!=200)throw new IOException("HTTP "+conn.getResponseCode()+" for "+name);
 long total=conn.getContentLengthLong();if(total>0&&getFilesDir().getUsableSpace()<total+67108864L)throw new IOException("Not enough storage");
 long done=0,last=0;try(InputStream in=conn.getInputStream();OutputStream out=new FileOutputStream(tmp)){byte[] buf=new byte[1048576];int n;while((n=in.read(buf))!=-1){if(cancelled)throw new IOException("Cancelled");out.write(buf,0,n);done+=n;if(System.currentTimeMillis()-last>500){show("Downloading "+name+"\\n"+(done/1048576)+" MiB"+(total>0?" / "+(total/1048576)+" MiB":""));last=System.currentTimeMillis();}}}
 if(cancelled||(total>0&&done!=total))throw new IOException("Incomplete download");
 try(DataInputStream in=new DataInputStream(new FileInputStream(tmp))){if(in.readInt()!=0x47475546)throw new IOException("Not a GGUF file");}
 if(!tmp.renameTo(target))throw new IOException("Could not save model");model=target;show("Ready: "+name+" ("+(done/1048576)+" MiB)");
 }catch(Exception e){show("Download failed: "+e.getMessage());}finally{if(conn!=null)conn.disconnect();tmp.delete();runOnUiThread(()->{download.setEnabled(true);pick.setEnabled(true);run.setEnabled(model!=null);});}}).start();
 }).show();
 }
 protected void onActivityResult(int r,int c,Intent d){super.onActivityResult(r,c,d);if(r!=1||c!=RESULT_OK||d==null)return;pick.setEnabled(false);download.setEnabled(false);run.setEnabled(false);new Thread(()->{try{File tmp=new File(getFilesDir(),"model.tmp");try(InputStream in=getContentResolver().openInputStream(d.getData());OutputStream out=new FileOutputStream(tmp)){byte[] buf=new byte[1048576];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);}File target=new File(getFilesDir(),"model.gguf");if(!tmp.renameTo(target))throw new IOException("Model rename failed");model=target;show("Model ready: "+model.length()+" bytes");runOnUiThread(()->run.setEnabled(true));}catch(Exception e){show(e.toString());}finally{runOnUiThread(()->{pick.setEnabled(true);download.setEnabled(true);});}}).start();}
}
