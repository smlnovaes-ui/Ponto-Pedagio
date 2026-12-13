package br.com.pontopedagio.core;
import java.io.*;
import java.net.URI;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;
/** Shared, local public-source cache. No driver, appointment, tariff approval or model transcript. */
public final class SharedResearchMemory {
 private static final int MAX_BYTES=2_000_000,MAX_ENTRIES=32;
 private static final Duration TTL=Duration.ofHours(6);
 private final Path root;private final Clock clock;
 public SharedResearchMemory(Path root,Clock clock){this.root=Objects.requireNonNull(root);this.clock=Objects.requireNonNull(clock);}
 @FunctionalInterface public interface Fetch{SourceDiscovery.Page get()throws IOException;}
 public record Lookup(SourceDiscovery.Page page,boolean reused){}
 private static byte[] hash(byte[] bytes){try{return MessageDigest.getInstance("SHA-256").digest(bytes);}catch(Exception e){throw new IllegalStateException(e);}}
 private static String key(URI uri){var s=new StringBuilder();for(byte b:hash(uri.toString().getBytes(StandardCharsets.UTF_8)))s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();}
 private Path path(URI uri){return root.resolve(key(uri)+".cache");}
 private static boolean directory(URI uri){return uri.toString().replaceFirst("/$","").equals(SourceDiscovery.DIRECTORY);}
 private static boolean concession(SourceDiscovery.Link link){return link.kind()==SourceDiscovery.Kind.CONCESSION&&directory(link.discoveredFrom())&&SourceDiscovery.allowed(link.url())&&link.url().getPath().substring(URI.create(SourceDiscovery.DIRECTORY).getPath().length()).matches("/[A-Za-z0-9_-]+/?");}
 public Lookup directory(Fetch fetch,boolean refresh)throws IOException{return get(URI.create(SourceDiscovery.DIRECTORY),fetch,refresh);}
 public Lookup concession(SourceDiscovery.Link link,Fetch fetch,boolean refresh)throws IOException{if(!concession(link))throw new IllegalArgumentException("Fonte não autorizada");return get(link.url(),fetch,refresh);}
 private synchronized Lookup get(URI uri,Fetch fetch,boolean refresh)throws IOException{
  if(!refresh){var cached=read(uri);if(cached.isPresent())return new Lookup(cached.get(),true);}
  var page=fetch.get();
  if(!uri.equals(page.url())||page.fetchedAt().isAfter(clock.instant())||page.html().isBlank()||page.html().getBytes(StandardCharsets.UTF_8).length>MAX_BYTES)throw new IOException("Fonte incompatível");
  try{write(page);}catch(IOException ignored){/* public fetch remains usable when cache storage fails */}
  return new Lookup(page,false);
 }
 private Optional<SourceDiscovery.Page> read(URI uri){
  try{Path p=path(uri);if(!Files.isRegularFile(p)||Files.size(p)>MAX_BYTES+4096)return Optional.empty();byte[] all=Files.readAllBytes(p);if(all.length<32)return Optional.empty();byte[] payload=Arrays.copyOf(all,all.length-32);if(!MessageDigest.isEqual(hash(payload),Arrays.copyOfRange(all,all.length-32,all.length)))return Optional.empty();
   try(var in=new DataInputStream(new ByteArrayInputStream(payload))){if(in.readInt()!=1||!in.readUTF().equals(uri.toString()))return Optional.empty();Instant at=Instant.ofEpochMilli(in.readLong());Instant now=clock.instant();if(at.isAfter(now)||!now.isBefore(at.plus(TTL)))return Optional.empty();int count=in.readInt();if(count<1||count>MAX_BYTES||count!=in.available())return Optional.empty();byte[] body=new byte[count];in.readFully(body);return Optional.of(new SourceDiscovery.Page(uri,at,new String(body,StandardCharsets.UTF_8)));}
  }catch(IOException|RuntimeException e){return Optional.empty();}
 }
 private void write(SourceDiscovery.Page page)throws IOException{
  var buffer=new ByteArrayOutputStream();try(var out=new DataOutputStream(buffer)){out.writeInt(1);out.writeUTF(page.url().toString());out.writeLong(page.fetchedAt().toEpochMilli());byte[] b=page.html().getBytes(StandardCharsets.UTF_8);out.writeInt(b.length);out.write(b);}byte[] payload=buffer.toByteArray();buffer.write(hash(payload));
  Files.createDirectories(root);Path tmp=Files.createTempFile(root,"source-",".tmp");try{Files.write(tmp,buffer.toByteArray());Files.move(tmp,path(page.url()),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(tmp);}
  try(var files=Files.list(root)){var entries=files.filter(p->p.getFileName().toString().matches("[0-9a-f]{64}\\.cache")).sorted(Comparator.comparingLong(SharedResearchMemory::modified).reversed()).collect(java.util.stream.Collectors.toList());for(int i=MAX_ENTRIES;i<entries.size();i++)Files.deleteIfExists(entries.get(i));}
 }
 private static long modified(Path p){try{return Files.getLastModifiedTime(p).toMillis();}catch(IOException e){return 0;}}
 /** Fresh catalog and tariffs remain independent; cache is only discovery context. */
 public StatementInvestigation.Provider provider(StatementInvestigation.Provider upstream,boolean refresh){
  return new StatementInvestigation.Provider(){
   public NationalPlazaCatalog.Catalog catalog()throws IOException{return upstream.catalog();}
   public SourceDiscovery.Page directory()throws IOException{return SharedResearchMemory.this.directory(upstream::directory,refresh).page();}
   public SourceDiscovery.Page concession(SourceDiscovery.Link link)throws IOException{return SharedResearchMemory.this.concession(link,()->upstream.concession(link),refresh).page();}
  };
 }
}
