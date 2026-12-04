package cyberchat.client.service;

import cyberchat.common.*;
import com.google.gson.*;
import java.nio.charset.*;
import java.util.*;
import org.signal.libsignal.protocol.*;
import org.signal.libsignal.protocol.ecc.*;
import org.signal.libsignal.protocol.kem.*;
import org.signal.libsignal.protocol.message.*;
import org.signal.libsignal.protocol.state.*;
import org.signal.libsignal.protocol.state.impl.*;
import org.signal.libsignal.protocol.util.KeyHelper;
import static cyberchat.common.Json.*;

/** Uses libsignal (PQXDH/ratchet). The server receives public bundles and encrypted envelopes only. */
public final class CryptoService {
    private final Vault vault;
    private final IdentityKeyPair identity;
    private final Store store;
    private final int registration;
    private final SignedPreKeyRecord signed;
    private final KyberPreKeyRecord kyber;
    public final String deviceId;
    private boolean loading=true;
    private JsonObject state;
    public CryptoService(Vault vault) throws Exception {
        this.vault=vault;JsonObject saved=vault.get("identity");
        if(saved.isEmpty()){
            identity=IdentityKeyPair.generate();registration=KeyHelper.generateRegistrationId(false);deviceId=id();
            ECPrivateKey ec=ECPrivateKey.generate();ECKeyPair pair=new ECKeyPair(ec.publicKey(),ec);signed=new SignedPreKeyRecord(1,System.currentTimeMillis(),pair,identity.getPrivateKey().calculateSignature(pair.getPublicKey().serialize()));
            KEMKeyPair kp=KEMKeyPair.generate(KEMKeyType.KYBER_1024);kyber=new KyberPreKeyRecord(1,System.currentTimeMillis(),kp,identity.getPrivateKey().calculateSignature(kp.getPublicKey().serialize()));
            vault.put("identity",obj("identity",Crypto.b64(identity.serialize()),"registration",registration,"deviceId",deviceId,"signed",Crypto.b64(signed.serialize()),"kyber",Crypto.b64(kyber.serialize())));
        }else{identity=new IdentityKeyPair(Crypto.un64(s(saved,"identity")));registration=(int)l(saved,"registration");deviceId=s(saved,"deviceId");signed=new SignedPreKeyRecord(Crypto.un64(s(saved,"signed")));kyber=new KyberPreKeyRecord(Crypto.un64(s(saved,"kyber")));}
        state=vault.get("signal");if(state.isEmpty())state=obj("sessions",obj(),"trusted",obj(),"used",obj());
        store=new Store(identity,registration);store.storeSignedPreKey(1,signed);store.storeKyberPreKey(1,kyber);
        for(String did:o(state,"sessions").keySet())store.storeSession(address(did),new SessionRecord(Crypto.un64(s(o(state,"sessions"),did))));
        for(String did:o(state,"trusted").keySet())store.saveIdentity(address(did),new IdentityKey(Crypto.un64(s(o(state,"trusted"),did))));loading=false;
    }
    private SignalProtocolAddress address(String did){return new SignalProtocolAddress(did,1);}
    public synchronized JsonObject bundle() throws Exception {return obj("registration",registration,"identity",Crypto.b64(identity.getPublicKey().serialize()),"signed",Crypto.b64(signed.getKeyPair().getPublicKey().serialize()),"signature",Crypto.b64(signed.getSignature()),"kyber",Crypto.b64(kyber.getKeyPair().getPublicKey().serialize()),"kyberSignature",Crypto.b64(kyber.getSignature()));}
    public synchronized String fingerprint(){return Crypto.sha(identity.getPublicKey().serialize()).replaceAll("(.{4})","$1 ").strip();}
    public synchronized JsonObject encrypt(JsonObject content,JsonArray devices,String aad) throws Exception {
        byte[] key=Crypto.random(32);JsonObject keys=obj();
        for(JsonElement e:devices){JsonObject d=e.getAsJsonObject();String did=s(d,"id");
            if(did.equals(deviceId)){keys.add(did,obj("type",0,"data",Crypto.b64(Crypto.seal(vault.key,key,aad))));continue;}
            SignalProtocolAddress address=address(did);JsonObject b=parse(s(d,"bundle"));IdentityKey peer=new IdentityKey(Crypto.un64(s(b,"identity")));
            if(!store.isTrustedIdentity(address,peer,IdentityKeyStore.Direction.SENDING))throw new IllegalArgumentException("Chiave del contatto cambiata. Verifica la sua identità prima di continuare");
            if(!store.containsSession(address)) {
                PreKeyBundle pb=new PreKeyBundle((int)l(b,"registration"),1,-1,null,1,new ECPublicKey(Crypto.un64(s(b,"signed"))),Crypto.un64(s(b,"signature")),peer,1,new KEMPublicKey(Crypto.un64(s(b,"kyber"))),Crypto.un64(s(b,"kyberSignature")));
                new SessionBuilder(store,address).process(pb);
            }
            CiphertextMessage m=new SessionCipher(store,address).encrypt(key);keys.add(did,obj("type",m.getType(),"data",Crypto.b64(m.serialize())));
        }
        JsonObject result=obj("ciphertext",Crypto.b64(Crypto.seal(key,GSON.toJson(content).getBytes(StandardCharsets.UTF_8),aad)),"keys",keys);
        vault.put("signal",state);Arrays.fill(key,(byte)0);return result;
    }
    public synchronized JsonObject decrypt(JsonObject message) throws Exception {
        String id=s(message,"id");JsonObject cached=vault.get("message:"+id);if(!cached.isEmpty())return cached;
        JsonObject payload=o(message,"payload"),envelope=o(o(payload,"keys"),deviceId);if(envelope.isEmpty())return obj("text","Cronologia non disponibile su questo dispositivo","unavailable",true);
        String aad=s(message,"conversation_id")+":"+s(message,"client_id");byte[] key;
        if(l(envelope,"type")==0)key=Crypto.open(vault.key,Crypto.un64(s(envelope,"data")),aad);
        else{SessionCipher cipher=new SessionCipher(store,address(s(message,"device")));byte[] raw=Crypto.un64(s(envelope,"data"));key=l(envelope,"type")==CiphertextMessage.PREKEY_TYPE?cipher.decrypt(new PreKeySignalMessage(raw)):cipher.decrypt(new SignalMessage(raw));}
        JsonObject content=parse(new String(Crypto.open(key,Crypto.un64(s(payload,"ciphertext")),aad),StandardCharsets.UTF_8));vault.put("message:"+id,content);vault.put("signal",state);Arrays.fill(key,(byte)0);return content;
    }
    private final class Store extends InMemorySignalProtocolStore {
        Store(IdentityKeyPair p,int r){super(p,r);}
        @Override public void storeSession(SignalProtocolAddress a,SessionRecord r){super.storeSession(a,r);if(state!=null)o(state,"sessions").addProperty(a.getName(),Crypto.b64(r.serialize()));}
        @Override public IdentityKeyStore.IdentityChange saveIdentity(SignalProtocolAddress a,IdentityKey key){IdentityKeyStore.IdentityChange r=super.saveIdentity(a,key);if(state!=null)o(state,"trusted").addProperty(a.getName(),Crypto.b64(key.serialize()));return r;}
        @Override public void markKyberPreKeyUsed(int id,int signedId,ECPublicKey base) throws ReusedBaseKeyException {
            String k=id+":"+signedId+":"+Crypto.b64(base.serialize());if(!loading&&o(state,"used").has(k))throw new ReusedBaseKeyException("Chiave già utilizzata");o(state,"used").addProperty(k,true);
        }
    }
}
