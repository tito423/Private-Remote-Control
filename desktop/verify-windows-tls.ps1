param([int]$Port,[string]$Fingerprint)
$ErrorActionPreference = 'Stop'
Add-Type -TypeDefinition @'
using System;
using System.IO;
using System.Net.Sockets;
using System.Net.Security;
using System.Security.Authentication;
using System.Security.Cryptography;
using System.Security.Cryptography.X509Certificates;

public static class PrivateServerRdpTlsCheck {
    static byte[] Read(Stream stream,int bytes) {
        var data = new byte[bytes];
        for (int offset = 0; offset < bytes;) {
            int count = stream.Read(data,offset,bytes-offset);
            if (count <= 0) throw new EndOfStreamException();
            offset += count;
        }
        return data;
    }
    public static string Verify(int port,string expected) {
        using (var client = new TcpClient()) {
            if (!client.ConnectAsync("127.0.0.1",port).Wait(5000)) throw new IOException("Local RDP TCP timed out");
            using (var stream = client.GetStream()) {
                stream.ReadTimeout = 6500;
                stream.WriteTimeout = 6500;
                byte[] negotiation = {3,0,0,19,14,224,0,0,0,0,0,1,0,8,0,2,0,0,0};
                stream.Write(negotiation,0,negotiation.Length);
                byte[] tpkt = Read(stream,4);
                int length = tpkt[2] * 256 + tpkt[3] - 4;
                if (tpkt[0] != 3 || length != 15) throw new IOException("Invalid RDP negotiation reply");
                byte[] response = Read(stream,length);
                if (response[7] != 2 || response[11] != 2) throw new IOException("Windows did not select NLA");
                using (var tls = new SslStream(stream,false,(sender,certificate,chain,errors) => {
                    if (certificate == null) return false;
                    using (var sha = SHA256.Create())
                    using (var leaf = new X509Certificate2(certificate)) {
                        var current = BitConverter.ToString(sha.ComputeHash(leaf.RawData)).Replace("-","");
                        return String.Equals(expected,current,StringComparison.OrdinalIgnoreCase)
                            && DateTime.Now >= leaf.NotBefore && DateTime.Now < leaf.NotAfter;
                    }
                })) {
                    tls.AuthenticateAsClient("localhost",null,SslProtocols.Tls12 | (SslProtocols)12288,false);
                    if (!tls.IsEncrypted || !tls.IsSigned) throw new IOException("RDP TLS was not authenticated");
                    return tls.SslProtocol.ToString();
                }
            }
        }
    }
}
'@
[PrivateServerRdpTlsCheck]::Verify($Port,$Fingerprint)
