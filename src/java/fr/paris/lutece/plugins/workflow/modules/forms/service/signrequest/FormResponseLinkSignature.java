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

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.Date;
import java.util.regex.Pattern;

import jakarta.servlet.http.HttpServletRequest;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.util.signrequest.AbstractPrivateKeyAuthenticator;

/**
 * Signature of the links of the complete and resubmit response tasks.
 * <p>
 * The link carries the id of the resource history and the id of the task. The authenticator of library-signrequest hashes the concatenation of
 * its signature elements without any separator: the signature of (4162, 6218) was also the signature of (416, 26218) and (41626, 218). The two
 * ids are therefore signed as one element, {@code id_history:id_task}, and each id is read in its canonical form only (digits, no sign, no
 * leading zero): a link is valid for exactly one pair of ids.
 * </p>
 */
public final class FormResponseLinkSignature
{
    private static final Logger LOGGER = LogManager.getLogger( );
    public static final String PARAMETER_ID_HISTORY = "id_history";
    public static final String PARAMETER_ID_TASK = "id_task";
    public static final String PARAMETER_SIGNATURE = "signature";
    public static final String PARAMETER_TIMESTAMP = "timestamp";

    private static final String SEPARATOR = ":";
    private static final Pattern CANONICAL_ID = Pattern.compile( "[1-9][0-9]{0,9}" );
    private static final Pattern TIMESTAMP = Pattern.compile( "[0-9]{1,18}" );

    /**
     * Private constructor
     */
    private FormResponseLinkSignature( )
    {
    }

    /**
     * Builds the signature of a link
     *
     * @param authenticator
     *            the authenticator of the page of the link
     * @param nIdHistory
     *            the id of the resource history
     * @param nIdTask
     *            the id of the task
     * @param strTimestamp
     *            the timestamp of the link
     * @return the signature
     */
    public static String buildSignature( AbstractPrivateKeyAuthenticator authenticator, int nIdHistory, int nIdTask, String strTimestamp )
    {
        return authenticator.buildSignature( Collections.singletonList( signedIds( nIdHistory, nIdTask ) ), strTimestamp );
    }

    /**
     * Checks the signature of a request: the ids are canonical, the timestamp is within the validity period of the authenticator and the
     * signature is the one of these ids
     *
     * @param authenticator
     *            the authenticator of the page
     * @param request
     *            the request
     * @return true if the request carries a valid signature for its ids
     */
    public static boolean isRequestAuthenticated( AbstractPrivateKeyAuthenticator authenticator, HttpServletRequest request )
    {
        String strIdHistory = request.getParameter( PARAMETER_ID_HISTORY );
        String strIdTask = request.getParameter( PARAMETER_ID_TASK );
        String strSignature = request.getParameter( PARAMETER_SIGNATURE );
        String strTimestamp = request.getParameter( PARAMETER_TIMESTAMP );

        if ( strSignature == null || strTimestamp == null || !TIMESTAMP.matcher( strTimestamp ).matches( ) )
        {
            return false;
        }

        Integer nIdHistory = parseCanonicalId( strIdHistory );
        Integer nIdTask = parseCanonicalId( strIdTask );

        if ( nIdHistory == null || nIdTask == null || !isTimestampValid( authenticator, strTimestamp ) )
        {
            return false;
        }

        String strExpected = buildSignature( authenticator, nIdHistory, nIdTask, strTimestamp );

        return strExpected != null && MessageDigest.isEqual( strExpected.getBytes( StandardCharsets.UTF_8 ), strSignature.getBytes( StandardCharsets.UTF_8 ) );
    }

    /**
     * Parses an id in its canonical form only
     *
     * @param strId
     *            the id
     * @return the id, or null if it is missing, not canonical (sign, leading zero, other characters) or out of the int range
     */
    public static Integer parseCanonicalId( String strId )
    {
        if ( strId == null || !CANONICAL_ID.matcher( strId ).matches( ) )
        {
            return null;
        }

        long lId = Long.parseLong( strId );

        return lId <= Integer.MAX_VALUE ? (int) lId : null;
    }

    /**
     * The signed element: both ids, separated
     *
     * @param nIdHistory
     *            the id of the resource history
     * @param nIdTask
     *            the id of the task
     * @return the signed element
     */
    private static String signedIds( int nIdHistory, int nIdTask )
    {
        return Integer.toString( nIdHistory ) + SEPARATOR + Integer.toString( nIdTask );
    }

    /**
     * Checks the timestamp against the validity period of the authenticator (0: no limit), as library-signrequest does
     *
     * @param authenticator
     *            the authenticator
     * @param strTimestamp
     *            the timestamp, digits only
     * @return true if the timestamp is valid
     */
    private static boolean isTimestampValid( AbstractPrivateKeyAuthenticator authenticator, String strTimestamp )
    {
        long lPeriod = authenticator.getValidityTimePeriod( );

        if ( lPeriod == 0L )
        {
            return true;
        }

        boolean bValid = ( ( new Date( ).getTime( ) - Long.parseLong( strTimestamp ) ) / 1000L ) < lPeriod;

        if ( !bValid )
        {
            LOGGER.debug( "Workflow forms link: expired timestamp {}", strTimestamp );
        }

        return bValid;
    }
}
