// SPDX-License-Identifier: GPL-3.0-or-later
package org.robot.iz;

import java.nio.ByteBuffer;
import java.security.*;
import java.security.spec.*;
import java.util.Arrays;
import javax.crypto.*;
import javax.crypto.spec.*;

final class Envelope {
    // Formats accepted by ECOVACS email verification (deebot-client 18.9.0).
    static byte[] wrap(byte[] der,byte[] value)throws GeneralSecurityException{
        X509EncodedKeySpec spec=new X509EncodedKeySpec(der);
        try{
            PublicKey rsa=KeyFactory.getInstance("RSA").generatePublic(spec);
            Cipher c=Cipher.getInstance("RSA/ECB/PKCS1Padding");
            c.init(Cipher.ENCRYPT_MODE,rsa);
            return c.doFinal(value);
        }catch(InvalidKeySpecException ec){
            PublicKey receiver=KeyFactory.getInstance("EC").generatePublic(spec);
            KeyPairGenerator gen=KeyPairGenerator.getInstance("EC");
            gen.initialize(new ECGenParameterSpec("secp256r1"));
            KeyPair pair=gen.generateKeyPair();
            byte[] raw=pair.getPublic().getEncoded();
            byte[] point=Arrays.copyOfRange(raw,raw.length-65,raw.length);
            if(point[0]!=4)throw new InvalidKeyException();
            KeyAgreement agree=KeyAgreement.getInstance("ECDH");
            agree.init(pair.getPrivate());agree.doPhase(receiver,true);
            Mac mac=Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(new byte[32],"HmacSHA256"));
            mac.init(new SecretKeySpec(mac.doFinal(agree.generateSecret()),"HmacSHA256"));
            mac.update(point);mac.update((byte)1);
            SecretKey key=new SecretKeySpec(mac.doFinal(),"AES");
            Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE,key);
            byte[] nonce=c.getIV(),data=c.doFinal(value);
            if(nonce.length!=12)throw new InvalidAlgorithmParameterException();
            return ByteBuffer.allocate(65+12+data.length).put(point).put(nonce).put(data).array();
        }
    }
}
