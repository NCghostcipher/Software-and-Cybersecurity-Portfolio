package cyberchat.server;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import javax.imageio.ImageIO;
import static cyberchat.common.Json.*;
import static cyberchat.server.Database.*;
import cyberchat.common.Protocol;
/** Fixed formats, bounded transfer, no original filenames in paths. Publish only after a complete validated file. */
final class SocialMedia {
    static final long MAX=24L*1024*1024;
    static Path path(String id) {
        return Path.of("data", "social-media", id);
    }
    static void send(Database db, String uid, String id, DataOutputStream out) throws Exception {
        try (var c=db.connection()) {
            SocialService.post(c, uid, id);
        }
        Path file=path(id);
        long len=Files.size(file);
        Protocol.write(out, obj("size", len, "ok", true));
        try (var input=Files.newInputStream(file)) {
            input.transferTo(out);
        }out.flush();
    }
    static void receive(Database db, String uid, String id, long size, DataInputStream in, DataOutputStream out) throws Exception {
        if (size<=0||size>MAX)throw new IllegalArgumentException("Massimo 24 MiB");
        String mime;
        try (var c=db.connection()) {
            var row=one(c, "SELECT mime FROM social_posts WHERE id=? AND author=? AND published=0", id, uid);
            if (row.isEmpty())throw new IllegalArgumentException("Caricamento scaduto");
            mime=s(row, "mime");
        }
        Path dir=path(id).getParent();
        Files.createDirectories(dir);
        Path temp=Files.createTempFile(dir, "upload-", ".part");
        try{
            try (var dest=Files.newOutputStream(temp)) {
                byte[] buf=new byte[65536];
                long left=size;
                while (left>0) {
                    int n=in.read(buf, 0, (int)Math.min(left, buf.length));
                    if (n<0)throw new EOFException();
                    dest.write(buf, 0, n);
                    left-=n;
                }
            }
            validate(temp, mime);
            synchronized(db) {
                try (var c=db.connection()) {
                    c.setAutoCommit(false);
                    if (exec(c, "UPDATE social_posts SET published=1,size_bytes=?,created=? WHERE id=? AND author=? AND published=0", size, System.currentTimeMillis(), id, uid)!=1)throw new IllegalArgumentException("Caricamento già completato");
                    Files.move(temp, path(id), StandardCopyOption.REPLACE_EXISTING);
                    try{
                        c.commit();
                    } catch (Exception e) {
                        Files.deleteIfExists(path(id));
                        throw e;
                    }
                }
            }
            Protocol.write(out, obj("ok", true));
        } finally{
            Files.deleteIfExists(temp);
        }
    }
    static void validate(Path file, String mime) throws Exception {
        if (mime.equals("video/mp4")) {
            byte[] data=Files.readAllBytes(file);
            ByteBuffer b=ByteBuffer.wrap(data);
            if (data.length<24||b.getInt(4)!=0x66747970)throw new IllegalArgumentException("Formato MP4 non valido");
            double duration=0;
            boolean video=false;
            for (Box box:boxes(b, 0, data.length))if (box.type==0x6d6f6f76)for (Box child:boxes(b, box.start, box.end)) {
                if (child.type==0x6d766864) {
                    int at=child.start;
                    boolean v1=b.get(at)==1;
                    int pos=at+(v1?20:12);
                    if (pos+(v1?12:8)>child.end)throw new IOException("Intestazione video incompleta");
                    long scale=Integer.toUnsignedLong(b.getInt(pos));
                    long ticks=v1?b.getLong(pos+4):Integer.toUnsignedLong(b.getInt(pos+4));
                    if (scale>0)duration=(double)ticks/scale;
                }
                if (child.type==0x7472616b)for (Box track:boxes(b, child.start, child.end))if (track.type==0x6d646961)for (Box h:boxes(b, track.start, track.end))
                if (h.type==0x68646c72&&h.end-h.start>=12&&b.getInt(h.start+8)==0x76696465)video=true;
            }
            if (!video||duration<=0||duration>60.05)throw new IllegalArgumentException("Scegli un MP4 con traccia video lungo al massimo 60 secondi");
        } else try (var input=ImageIO.createImageInputStream(file.toFile())) {
            var readers=ImageIO.getImageReaders(input);
            if (!readers.hasNext())throw new IOException("Immagine non valida");
            var r=readers.next();
            try{
                r.setInput(input);
                String type=r.getFormatName().toLowerCase();
                if (!(mime.equals("image/png")&&type.equals("png")||mime.equals("image/jpeg")&&type.equals("jpeg"))||(long)r.getWidth(0)*r.getHeight(0)>24_000_000)throw new IllegalArgumentException("Foto PNG o JPEG fino a 24 megapixel");
                r.read(0);
            } finally{
                r.dispose();
            }
        }
    }
    private record Box(int type, int start, int end) {
    }
    private static java.util.List<Box> boxes(ByteBuffer b, int from, int end) throws IOException {
        var result=new java.util.ArrayList<Box>();
        for (int at=from;at+8<=end;) {
            long size=Integer.toUnsignedLong(b.getInt(at));
            int header=8;
            if (size==1) {
                if (at+16>end)throw new IOException("MP4 incompleto");
                size=b.getLong(at+8);
                header=16;
            }if (size==0)size=end-at;
            if (size<header||size>end-at||result.size()>=4096)throw new IOException("Struttura MP4 non valida");
            result.add(new Box(b.getInt(at+4), at+header, at+(int)size));
            at+=(int)size;
        }return result;
    }
}
