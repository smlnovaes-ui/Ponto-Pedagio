package br.com.pontopedagio.core;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
/** Private device-local snapshots. No approval or evidence is restored as validated. */
public final class DraftStore {
 private final Path root;
 public DraftStore(Path root){this.root=root;}
 public record Snapshot(Map<String,String> values,Map<String,List<String>> lists){
  public Snapshot{values=Map.copyOf(values);var copy=new HashMap<String,List<String>>();lists.forEach((k,v)->copy.put(k,List.copyOf(v)));lists=Map.copyOf(copy);}
 }
 private static String id(String id){return UUID.fromString(id).toString();}
 private Path dir(String id){return root.resolve(id(id));}
 private static byte[] digest(byte[] bytes){try{return MessageDigest.getInstance("SHA-256").digest(bytes);}catch(Exception e){throw new IllegalStateException(e);}}
 private static void atomic(Path path,byte[] bytes)throws IOException{
  Files.createDirectories(path.getParent());Path temp=Files.createTempFile(path.getParent(),".write-",".tmp");
  try{try(var f=new FileOutputStream(temp.toFile())){f.write(bytes);f.getFD().sync();}Files.move(temp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(temp);}
 }
 private static void string(DataOutputStream out,String s)throws IOException{byte[] b=s.getBytes(StandardCharsets.UTF_8);if(b.length>1_000_000)throw new IOException("Campo extenso");out.writeInt(b.length);out.write(b);}
 private static String string(DataInputStream in)throws IOException{int n=in.readInt();if(n<0||n>1_000_000||n>in.available())throw new IOException("Campo inválido");byte[] b=new byte[n];in.readFully(b);return new String(b,StandardCharsets.UTF_8);}
 private static int count(DataInputStream in,int max)throws IOException{int n=in.readInt();if(n<0||n>max)throw new IOException("Quantidade inválida");return n;}
 public synchronized void save(String id,Snapshot snapshot)throws IOException{
  var bytes=new ByteArrayOutputStream();try(var out=new DataOutputStream(bytes)){out.writeInt(1);out.writeInt(snapshot.values().size());for(var e:new TreeMap<>(snapshot.values()).entrySet()){string(out,e.getKey());string(out,e.getValue());}out.writeInt(snapshot.lists().size());for(var e:new TreeMap<>(snapshot.lists()).entrySet()){string(out,e.getKey());out.writeInt(e.getValue().size());for(String v:e.getValue())string(out,v);}}
  byte[] payload=bytes.toByteArray();if(payload.length>8_000_000)throw new IOException("Rascunho extenso");bytes.write(digest(payload));atomic(dir(id).resolve("draft.bin"),bytes.toByteArray());atomic(root.resolve("active"),id(id).getBytes(StandardCharsets.US_ASCII));
 }
 public synchronized Optional<String> active()throws IOException{Path p=root.resolve("active");if(!Files.exists(p))return Optional.empty();return Optional.of(id(new String(Files.readAllBytes(p),StandardCharsets.US_ASCII)));}
 public synchronized Snapshot load(String id)throws IOException{
  Path p=dir(id).resolve("draft.bin");if(Files.size(p)>8_000_032)throw new IOException("Rascunho extenso");byte[] all=Files.readAllBytes(p);if(all.length<36)throw new IOException("Rascunho inválido");byte[] payload=Arrays.copyOf(all,all.length-32);if(!MessageDigest.isEqual(digest(payload),Arrays.copyOfRange(all,all.length-32,all.length)))throw new IOException("Rascunho corrompido");
  try(var in=new DataInputStream(new ByteArrayInputStream(payload))){if(in.readInt()!=1)throw new IOException("Versão desconhecida");var values=new HashMap<String,String>();for(int n=count(in,100);n>0;n--)if(values.put(string(in),string(in))!=null)throw new IOException("Campo duplicado");var lists=new HashMap<String,List<String>>();for(int n=count(in,100);n>0;n--){String key=string(in);var items=new ArrayList<String>();for(int k=count(in,10000);k>0;k--)items.add(string(in));if(lists.put(key,items)!=null)throw new IOException("Lista duplicada");}if(in.available()!=0)throw new IOException("Dados excedentes");return new Snapshot(values,lists);}
 }
 public synchronized List<String> list()throws IOException{if(!Files.exists(root))return List.of();try(var stream=Files.list(root)){return stream.filter(p->Files.isRegularFile(p.resolve("draft.bin"))).map(p->p.getFileName().toString()).filter(s->{try{return id(s).equals(s);}catch(Exception e){return false;}}).sorted().collect(java.util.stream.Collectors.toList());}}
 /** Keep the source audit local and immutable by content; never include it in the shared PDF. */
 public synchronized void saveMoreiraAudit(String id,String evidence)throws IOException{
  byte[] bytes=evidence.getBytes(StandardCharsets.UTF_8);
  if(bytes.length==0||bytes.length>200_000)throw new IOException("Auditoria indisponível");
  var hash=new StringBuilder();for(byte b:digest(bytes))hash.append(String.format(Locale.ROOT,"%02x",b&255));
  Path trace=dir(id).resolve("audit").resolve("moreira-"+hash+".txt");
  if(!Files.exists(trace))atomic(trace,bytes);
 }
 /** Archived PDFs never overwrite; same bytes are deduplicated into existing revision. */
 public synchronized Path archive(String id,String name,byte[] pdf)throws IOException{
  ShareDocument.validate(name,pdf,"");Path folder=dir(id).resolve("reports");Files.createDirectories(folder);
  for(int v=1;v<=9999;v++){Path p=folder.resolve(name.substring(0,name.length()-4)+"_v"+String.format(Locale.ROOT,"%04d",v)+".pdf");if(Files.exists(p)){if(Arrays.equals(Files.readAllBytes(p),pdf))return p;continue;}atomic(p,pdf);return p;}throw new IOException("Limite de versões");
 }
 public synchronized List<Path> reports(String id)throws IOException{Path folder=dir(id).resolve("reports");if(!Files.exists(folder))return List.of();try(var s=Files.list(folder)){return s.filter(p->Files.isRegularFile(p)&&p.getFileName().toString().endsWith(".pdf")).sorted().collect(java.util.stream.Collectors.toList());}}
}
