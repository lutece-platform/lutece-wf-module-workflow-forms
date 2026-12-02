/*
 * Copyright (c) 2002-2025, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.workflow.modules.forms.service.signrequest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.util.signrequest.RequestHashAuthenticator;
import fr.paris.lutece.util.signrequest.security.HashService;
import fr.paris.lutece.util.signrequest.security.Sha1HashService;

/**
 * The key that signs the links is never the public default the module used to ship.
 */
public class AuthenticatorProducerTest extends LuteceTestCase
{
    private static final String PREFIX = "workflow-forms.completeFormResponseRequestAuthenticator";
    private static final String TIMESTAMP = "1700000000000";
    private static final List<String> ELEMENTS = List.of( "12", "34" );

    @Test
    public void testMissingOrFormerDefaultKeyIsPublic( )
    {
        assertTrue( AuthenticatorProducer.isPublicKey( null ) );
        assertTrue( AuthenticatorProducer.isPublicKey( "  " ) );
        assertTrue( AuthenticatorProducer.isPublicKey( AuthenticatorProducer.LEGACY_PUBLIC_PRIVATE_KEY ) );
        assertFalse( AuthenticatorProducer.isPublicKey( "a key of the site" ) );
    }

    @Test
    public void testConfiguredKeyIsKept( )
    {
        assertEquals( "a key of the site", AuthenticatorProducer.resolvePrivateKey( "a key of the site", PREFIX ) );
    }

    @Test
    public void testSignatureIsNotBuiltWithTheFormerDefaultKey( )
    {
        HashService hashService = new Sha1HashService( );
        String strForged = new RequestHashAuthenticator( hashService, ELEMENTS, AuthenticatorProducer.LEGACY_PUBLIC_PRIVATE_KEY ).buildSignature( ELEMENTS, TIMESTAMP );

        for ( String strConfiguredKey : new String [ ] { null, "", AuthenticatorProducer.LEGACY_PUBLIC_PRIVATE_KEY } )
        {
            String strKey = AuthenticatorProducer.resolvePrivateKey( strConfiguredKey, PREFIX );
            String strSignature = new RequestHashAuthenticator( hashService, ELEMENTS, strKey ).buildSignature( ELEMENTS, TIMESTAMP );

            assertFalse( AuthenticatorProducer.isPublicKey( strKey ) );
            assertNotEquals( strForged, strSignature );
            // the key is stable and proper to the authenticator: a link signed earlier is still accepted
            assertEquals( strKey, AuthenticatorProducer.resolvePrivateKey( strConfiguredKey, PREFIX ) );
            assertNotEquals( strKey, AuthenticatorProducer.resolvePrivateKey( strConfiguredKey, PREFIX + ".other" ) );
        }
    }
}
