package se.sllm.bench;
import android.app.*;
import android.os.Bundle;
import java.lang.Process;
import android.content.*;
import android.widget.*;
import java.io.*;
import java.util.*;
public class MainActivity extends Activity {
 TextView log; Button pick, run, download; Spinner sizes, quants, prompts; CheckBox[] modes; volatile boolean cancelled; boolean busy; File model; volatile Process process;
 void show(String s){runOnUiThread(()->log.setText(s));}
 public void onCreate(Bundle b){super.onCreate(b); LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(24,48,24,24);
 sizes=new Spinner(this); sizes.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"0.5B","1.5B","3B","7B"}));l.addView(sizes);sizes.setSelection(2);
 quants=new Spinner(this);quants.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Q4_K_M","Q5_K_M","Q8_0"}));l.addView(quants);
 prompts=new Spinner(this);prompts.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"128","512","2048","8192"}));prompts.setSelection(3);l.addView(prompts);
 download=new Button(this);download.setText("Download / select Qwen2.5 Instruct");l.addView(download);download.setOnClickListener(v->downloadModel());
 pick=new Button(this);pick.setText("Import GGUF model");l.addView(pick);run=new Button(this);run.setText("Run selected benchmarks");run.setEnabled(false);l.addView(run);
 String[] labels={"CPU","GPU","NPU","CPU + GPU","CPU + NPU","GPU + NPU","CPU + GPU + NPU"};
 modes=new CheckBox[labels.length];for(int i=0;i<labels.length;i++){modes[i]=new CheckBox(this);modes[i].setText(labels[i]);modes[i].setChecked(true);l.addView(modes[i]);}
 Button stop=new Button(this);stop.setText("Stop");l.addView(stop);stop.setOnClickListener(v->{cancelled=true;Process p=process;if(p!=null)p.destroy();});
 log=new TextView(this);log.setText("Select or download a GGUF model. Default prompt: 8192 tokens. Unsupported hardware modes are skipped.");ScrollView sc=new ScrollView(this);sc.addView(log);l.addView(sc,new LinearLayout.LayoutParams(-1,0,1));setContentView(l);
 android.widget.AdapterView.OnItemSelectedListener listener=new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(android.widget.AdapterView<?> parent,android.view.View view,int position,long id){if(!busy)refreshCache();}public void onNothingSelected(android.widget.AdapterView<?> parent){}};
 sizes.setOnItemSelectedListener(listener);quants.setOnItemSelectedListener(listener);refreshCache();
 pick.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,1);});
 run.setOnClickListener(v->{int prompt=Integer.parseInt(prompts.getSelectedItem().toString());boolean[] selected=new boolean[modes.length];for(int i=0;i<modes.length;i++)selected[i]=modes[i].isChecked();cancelled=false;setBusy(true);run.setEnabled(false);pick.setEnabled(false);download.setEnabled(false);new Thread(()->{try{
 StringBuilder report=new StringBuilder();
 for(int i=0;i<selected.length&&!cancelled;i++){if(!selected[i])continue;
 report.append("\n=== ").append(labels[i]).append(" ===\n");
 boolean hex=i==2||i==4||i==5||i==6;
 boolean snap=i!=0;
 String exe=getApplicationInfo().nativeLibraryDir+(i==0?"/libbench.so":(i==2||i==4)?"/libbench_hexagon.so":snap?"/libbench_snapdragon.so":"/libbench_vulkan.so");
 if(!new File(exe).exists()){report.append("UNAVAILABLE: backend binary absent.\n");show(report.toString());continue;}
 int[][] attempts=i==0?new int[][]{{512,128}}:new int[][]{{128,32},{64,16},{32,8}};
 for(int[] batch:attempts){if(cancelled)break;boolean lost=false;
 ArrayList<String> args=new ArrayList<>(Arrays.asList(exe,"-m",model.getAbsolutePath(),"-ngl",i==0?"0":(i==1||i==2||i==5)?"99":"16","-p",String.valueOf(prompt),"-b",String.valueOf(batch[0]),"-ub",String.valueOf(batch[1]),"-n","128","-r","3","-o","json"));
 if(snap){args.add("--device");args.add(i==1||i==3?"GPUOpenCL":i==5||i==6?"GPUOpenCL,HTP0":"HTP0");args.add("--mmap");args.add("0");}
 ProcessBuilder pb=new ProcessBuilder(args);
 if(hex){File dsp=new File(ensureStorage(),"hexagon");if(!dsp.isDirectory()&&!dsp.mkdirs())throw new IOException("Cannot create DSP directory");
 for(String name:getAssets().list("hexagon")){File target=new File(dsp,name);try(InputStream in=getAssets().open("hexagon/"+name);OutputStream out=new FileOutputStream(target)){byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);}}
 pb.environment().put("ADSP_LIBRARY_PATH",dsp.getAbsolutePath()+";/vendor/lib/rfsa/adsp;/vendor/dsp;/system/lib/rfsa/adsp");
 pb.environment().put("GGML_HEXAGON_DEVICES","HTP0");pb.environment().put("GGML_HEXAGON_EXPERIMENTAL","1");
 report.append("Experimental Hexagon offload requested; CPU fallback possible. Verify HTP execution in logs.\n");
 }
 pb.directory(getFilesDir());
 pb.environment().remove("GGML_BACKEND_PATH");
 pb.environment().put("LD_LIBRARY_PATH",getApplicationInfo().nativeLibraryDir+(snap?":/vendor/lib64:/vendor/lib64/egl:/odm/lib64":""));
 pb.redirectErrorStream(true);if(snap)report.append("Snapdragon backend requested (OpenCL for GPU modes); vendor library access depends on Android linker policy.\n");
 report.append("Starting native benchmark: prompt="+prompt+", batch="+batch[0]+", microbatch="+batch[1]+"; 3 repetitions.\n");show(report.toString());process=pb.start();
 try(BufferedReader reader=new BufferedReader(new InputStreamReader(process.getInputStream()))){String line;while((line=reader.readLine())!=null){if(line.contains("DeviceLost")||line.contains("device lost"))lost=true;report.append(line).append('\n');show(report.toString());}}
 int code=process.waitFor();process=null;report.append("Exit: ").append(code).append(i==0?"":"; inspect backend placement logs; hardware utilization not independently verified").append('\n');show(report.toString());
 if(code==0||!lost||cancelled)break;
 report.append("Vulkan device lost; retrying with smaller batch if available. Failed attempt is not a benchmark result.\n");show(report.toString());
 }
 }
 try(FileWriter writer=new FileWriter(new File(getFilesDir(),"benchmark-last.txt"))){writer.write(report.toString());}
 }catch(Exception e){show(e.toString());}finally{process=null;runOnUiThread(()->{setBusy(false);run.setEnabled(true);pick.setEnabled(true);download.setEnabled(true);});}}).start();});
 }
 String selectedName(){return "qwen2.5-"+sizes.getSelectedItem().toString().toLowerCase(java.util.Locale.ROOT)+"-instruct-"+quants.getSelectedItem().toString().toLowerCase(java.util.Locale.ROOT)+".gguf";}
 boolean validCache(File file){if(!file.isFile()||file.length()<24)return false;try(DataInputStream in=new DataInputStream(new FileInputStream(file))){return in.readInt()==0x47475546;}catch(IOException e){return false;}}
 void refreshCache(){File file=new File(getFilesDir(),selectedName());boolean cached=validCache(file);model=cached?file:null;download.setText(cached?"Use downloaded model":"Download selected model");run.setEnabled(cached);show(cached?"Already downloaded: "+file.getName()+" ("+(file.length()/1048576)+" MiB)":"Not downloaded: "+file.getName());}
 void setBusy(boolean value){busy=value;sizes.setEnabled(!value);quants.setEnabled(!value);prompts.setEnabled(!value);}
 File ensureStorage() throws IOException {
 File dir=getFilesDir();
 if(dir==null)throw new IOException("Android returned no private storage directory");
 if(!dir.isDirectory()&&!dir.mkdirs()&&!dir.isDirectory())throw new IOException("Cannot create storage directory: "+dir);
 if(!dir.canWrite())throw new IOException("Storage directory is not writable: "+dir);
 return dir;
 }
 void downloadModel(){
 String size=sizes.getSelectedItem().toString(), quant=quants.getSelectedItem().toString();
 String name="qwen2.5-"+size.toLowerCase(java.util.Locale.ROOT)+"-instruct-"+quant.toLowerCase(java.util.Locale.ROOT)+".gguf";
 String url="https://huggingface.co/Qwen/Qwen2.5-"+size+"-Instruct-GGUF/resolve/main/"+name;
 File target=new File(getFilesDir(),name);
 if(validCache(target)){model=target;show("Cached model ready: "+name);run.setEnabled(true);return;}
 new AlertDialog.Builder(this).setTitle("Download "+size+" "+quant+"?").setMessage("Model files may use several GB of storage and data. Wi-Fi recommended.").setNegativeButton("Cancel",null).setPositiveButton("Download",(d,w)->{
 cancelled=false;setBusy(true);download.setEnabled(false);pick.setEnabled(false);run.setEnabled(false);
 new Thread(()->{File tmp=null;java.net.HttpURLConnection conn=null;try{
 File dir=ensureStorage();tmp=File.createTempFile("gguf-download-", ".part",dir);
 conn=(java.net.HttpURLConnection)new java.net.URL(url).openConnection();conn.setConnectTimeout(20000);conn.setReadTimeout(30000);conn.setInstanceFollowRedirects(true);
 if(conn.getResponseCode()!=200)throw new IOException("HTTP "+conn.getResponseCode()+" for "+name);
 long total=conn.getContentLengthLong();if(total>0&&getFilesDir().getUsableSpace()<total+67108864L)throw new IOException("Not enough storage");
 long done=0,last=0;try(InputStream in=conn.getInputStream();OutputStream out=new FileOutputStream(tmp)){byte[] buf=new byte[1048576];int n;while((n=in.read(buf))!=-1){if(cancelled)throw new IOException("Cancelled");out.write(buf,0,n);done+=n;if(System.currentTimeMillis()-last>500){show("Downloading "+name+"\n"+(done/1048576)+" MiB"+(total>0?" / "+(total/1048576)+" MiB":""));last=System.currentTimeMillis();}}}
 if(cancelled||(total>0&&done!=total))throw new IOException("Incomplete download");
 try(DataInputStream in=new DataInputStream(new FileInputStream(tmp))){if(in.readInt()!=0x47475546)throw new IOException("Not a GGUF file");}
 if(!tmp.renameTo(target))throw new IOException("Could not save model");model=target;show("Ready: "+name+" ("+(done/1048576)+" MiB)");
 }catch(Exception e){show("Download failed: "+e.getMessage());}finally{if(conn!=null)conn.disconnect();if(tmp!=null)tmp.delete();runOnUiThread(()->{setBusy(false);download.setEnabled(true);pick.setEnabled(true);run.setEnabled(model!=null);if(model!=null&&model.equals(target))download.setText("Use downloaded model");});}}).start();
 }).show();
 }
 protected void onActivityResult(int r,int c,Intent d){super.onActivityResult(r,c,d);if(r!=1||c!=RESULT_OK||d==null)return;setBusy(true);pick.setEnabled(false);download.setEnabled(false);run.setEnabled(false);new Thread(()->{try{File tmp=File.createTempFile("gguf-import-", ".part",ensureStorage());try(InputStream in=getContentResolver().openInputStream(d.getData());OutputStream out=new FileOutputStream(tmp)){byte[] buf=new byte[1048576];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);}File target=new File(getFilesDir(),"model.gguf");if(!tmp.renameTo(target))throw new IOException("Model rename failed");model=target;show("Model ready: "+model.length()+" bytes");runOnUiThread(()->run.setEnabled(true));}catch(Exception e){show(e.toString());}finally{runOnUiThread(()->{setBusy(false);pick.setEnabled(true);download.setEnabled(true);});}}).start();}
}
