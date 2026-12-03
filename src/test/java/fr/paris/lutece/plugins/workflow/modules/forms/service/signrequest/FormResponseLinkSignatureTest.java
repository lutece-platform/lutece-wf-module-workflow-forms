/*
 * Copyright (c) 2002-2026, City of Paris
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.util.signrequest.AbstractPrivateKeyAuthenticator;
import fr.paris.lutece.util.signrequest.RequestHashAuthenticator;
import fr.paris.lutece.util.signrequest.security.Sha1HashService;

/**
 * The signature of a link holds for exactly one (id_history, id_task): moving the cut between the two ids or adding a leading zero breaks it
 */
public class FormResponseLinkSignatureTest
{
    private static final String KEY = "key of the page";

    private static AbstractPrivateKeyAuthenticator authenticator( )
    {
        return new RequestHashAuthenticator( new Sha1HashService( ), List.of( "id_history", "id_task" ), KEY );
    }

    private static MockHttpServletRequest request( String strIdHistory, String strIdTask, String strSignature, String strTimestamp )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "id_history", strIdHistory );
        request.addParameter( "id_task", strIdTask );
        request.addParameter( "signature", strSignature );
        request.addParameter( "timestamp", strTimestamp );
        return request;
    }

    @Test
    public void testTheLinkOpensItsOwnPair( )
    {
        String strTimestamp = Long.toString( new Date( ).getTime( ) );
        String strSignature = FormResponseLinkSignature.buildSignature( authenticator( ), 4162, 6218, strTimestamp );

        assertTrue( FormResponseLinkSignature.isRequestAuthenticated( authenticator( ), request( "4162", "6218", strSignature, strTimestamp ) ) );
    }

    @Test
    public void testMovingTheCutBetweenTheIdsIsRefused( )
    {
        String strTimestamp = Long.toString( new Date( ).getTime( ) );
        String strSignature = FormResponseLinkSignature.buildSignature( authenticator( ), 4162, 6218, strTimestamp );

        // M01-1: with the former signature (concatenation without separator) these two pairs were accepted
        assertFalse( FormResponseLinkSignature.isRequestAuthenticated( authenticator( ), request( "416", "26218", strSignature, strTimestamp ) ) );
        assertFalse( FormResponseLinkSignature.isRequestAuthenticated( authenticator( ), request( "41626", "218", strSignature, strTimestamp ) ) );
    }

    @Test
    public void testNonCanonicalIdsAreRefused( )
    {
        String strTimestamp = Long.toString( new Date( ).getTime( ) );
        String strSignature = FormResponseLinkSignature.buildSignature( authenticator( ), 4160, 218, strTimestamp );

        assertFalse( FormResponseLinkSignature.isRequestAuthenticated( authenticator( ), request( "04160", "218", strSignature, strTimestamp ) ) );
        assertFalse( FormResponseLinkSignature.isRequestAuthenticated( authenticator( ), request( "4160", "0218", strSignature, strTimestamp ) ) );
        assertFalse( FormResponseLinkSignature.isRequestAuthenticated( authenticator( ), request( "+4160", "218", strSignature, strTimestamp ) ) );

        assertNull( FormResponseLinkSignature.parseCanonicalId( "0" ) );
        assertNull( FormResponseLinkSignature.parseCanonicalId( "2147483648" ) );
        assertNull( FormResponseLinkSignature.parseCanonicalId( "12a" ) );
        assertEquals( Integer.valueOf( 2147483647 ), FormResponseLinkSignature.parseCanonicalId( "2147483647" ) );
    }

    @Test
    public void testTheFormerSignatureIsRefused( )
    {
        String strTimestamp = Long.toString( new Date( ).getTime( ) );
        // signature of a link built before the fix: the two ids concatenated
        String strFormer = authenticator( ).buildSignature( List.of( "4162", "6218" ), strTimestamp );

        assertFalse( FormResponseLinkSignature.isRequestAuthenticated( authenticator( ), request( "4162", "6218", strFormer, strTimestamp ) ) );
    }

    @Test
    public void testTimestampAndSignatureAreChecked( )
    {
        String strTimestamp = Long.toString( new Date( ).getTime( ) );
        String strSignature = FormResponseLinkSignature.buildSignature( authenticator( ), 1, 2, strTimestamp );

        assertFalse( FormResponseLinkSignature.isRequestAuthenticated( authenticator( ), request( "1", "2", strSignature, "abc" ) ) );
        assertFalse( FormResponseLinkSignature.isRequestAuthenticated( authenticator( ), request( "1", "2", strSignature, Long.toString( new Date( ).getTime( ) + 1 ) ) ) );

        // validity period of the authenticator: an old link expires
        AbstractPrivateKeyAuthenticator authenticator = authenticator( );
        authenticator.setValidityTimePeriod( 60L );
        String strOld = Long.toString( new Date( ).getTime( ) - 3_600_000L );
        String strOldSignature = FormResponseLinkSignature.buildSignature( authenticator, 1, 2, strOld );
        assertFalse( FormResponseLinkSignature.isRequestAuthenticated( authenticator, request( "1", "2", strOldSignature, strOld ) ) );
        assertTrue( FormResponseLinkSignature.isRequestAuthenticated( authenticator, request( "1", "2", strSignature, strTimestamp ) ) );
    }
}
