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
package fr.paris.lutece.plugins.workflow.modules.forms.service.provider;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import fr.paris.lutece.plugins.workflow.modules.forms.service.signrequest.FormResponseLinkSignature;
import fr.paris.lutece.plugins.workflowcore.business.resource.ResourceHistory;
import fr.paris.lutece.plugins.workflowcore.service.resource.IResourceHistoryService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.util.signrequest.AbstractPrivateKeyAuthenticator;
import fr.paris.lutece.util.signrequest.RequestHashAuthenticator;
import fr.paris.lutece.util.signrequest.security.Sha1HashService;

/**
 * Without base url, the url of the task is left empty instead of failing the action that uses its markers. With one, the link is signed by the
 * authenticator of its page.
 */
public class CompleteFormResponseTaskInfoProviderTest extends LuteceTestCase
{
    private static final List<String> SIGNATURE_ELEMENTS = List.of( "id_history", "id_task" );

    private static class TestProvider extends AbstractCompleteFormResponseTaskInfoProvider
    {
        private final AbstractPrivateKeyAuthenticator _authenticator;

        TestProvider( AbstractPrivateKeyAuthenticator authenticator )
        {
            _authenticator = authenticator;
        }

        @Override
        protected AbstractPrivateKeyAuthenticator getRequestAuthenticator( )
        {
            return _authenticator;
        }

        @Override
        public String getPageName( )
        {
            return "test";
        }

        @Override
        protected String getInfoEntries( int nIdHistory )
        {
            return "entries";
        }

        @Override
        protected String getInfoMessage( int nIdHistory, int nIdTask )
        {
            return "message";
        }

        @Override
        protected String getMarkUrl( )
        {
            return "url";
        }

        @Override
        protected String getMarkMsg( )
        {
            return "msg";
        }

        @Override
        protected String getMarkEntries( )
        {
            return "entries";
        }
    }

    @Test
    public void testNoBaseUrlLeavesTheUrlEmpty( ) throws Exception
    {
        // the base url is read from the properties (no request), both empty in the test configuration
        assumeTrue( StringUtils.isBlank( AppPropertiesService.getProperty( "lutece.base.url" ) )
                && StringUtils.isBlank( AppPropertiesService.getProperty( "lutece.prod.url" ) ) );

        TestProvider provider = newProvider( authenticator( "key of the page" ) );

        String strJson = provider.getTaskResourceInfo( 1, 2, null );

        JsonNode json = new ObjectMapper( ).readTree( strJson );
        assertEquals( "", json.get( "url" ).asText( ) );
        assertEquals( "message", json.get( "msg" ).asText( ) );
        assertEquals( "entries", json.get( "entries" ).asText( ) );
    }

    @Test
    public void testLinkIsSignedByTheAuthenticatorOfThePage( ) throws Exception
    {
        // the base url is built from the request
        assumeTrue( !Boolean.parseBoolean( AppPropertiesService.getProperty( "workflow-forms.base_url.use_property" ) ) );

        TestProvider provider = newProvider( authenticator( "key of the page" ) );

        String strJson = provider.getTaskResourceInfo( 1, 2, new MockHttpServletRequest( ) );
        String strUrl = new ObjectMapper( ).readTree( strJson ).get( "url" ).asText( );
        assertTrue( StringUtils.isNotBlank( strUrl ) );

        // the request the user sends by following the link
        MockHttpServletRequest request = new MockHttpServletRequest( );
        for ( String strParameter : StringUtils.substringAfter( strUrl, "?" ).split( "&" ) )
        {
            request.addParameter( StringUtils.substringBefore( strParameter, "=" ), StringUtils.substringAfter( strParameter, "=" ) );
        }

        assertEquals( "1", request.getParameter( "id_history" ) );
        assertEquals( "2", request.getParameter( "id_task" ) );
        assertTrue( FormResponseLinkSignature.isRequestAuthenticated( authenticator( "key of the page" ), request ) );
        assertFalse( FormResponseLinkSignature.isRequestAuthenticated( authenticator( "key of another page" ), request ) );
    }

    /**
     * An action done in the back office, which has another host: the link of the user leads to the front office
     */
    @Test
    public void testLinkOfAnActionOfTheBackOfficeLeadsToTheFrontOffice( ) throws Exception
    {
        assumeTrue( !Boolean.parseBoolean( AppPropertiesService.getProperty( "workflow-forms.base_url.use_property" ) ) );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addHeader( "Host", "admin.example.test" );
        request.setServletPath( "/jsp/admin/plugins/forms/ManageDirectoryFormResponseDetails.jsp" );
        TestProvider provider = newProvider( authenticator( "key of the page" ) );

        System.setProperty( "lutece.prod.url", "https://front.example.test/site" );
        try
        {
            String strUrl = new ObjectMapper( ).readTree( provider.getTaskResourceInfo( 1, 2, request ) ).get( "url" ).asText( );
            assertTrue( strUrl.startsWith( "https://front.example.test/site/jsp/site/Portal.jsp" ), strUrl );
        }
        finally
        {
            System.clearProperty( "lutece.prod.url" );
        }
    }

    private static AbstractPrivateKeyAuthenticator authenticator( String strKey )
    {
        return new RequestHashAuthenticator( new Sha1HashService( ), SIGNATURE_ELEMENTS, strKey );
    }

    private TestProvider newProvider( AbstractPrivateKeyAuthenticator authenticator ) throws Exception
    {
        TestProvider provider = new TestProvider( authenticator );
        IResourceHistoryService resourceHistoryService = (IResourceHistoryService) Proxy.newProxyInstance( getClass( ).getClassLoader( ), new Class<?> [ ] {
                IResourceHistoryService.class
        }, ( proxy, method, args ) -> "findByPrimaryKey".equals( method.getName( ) ) ? new ResourceHistory( ) : null );
        Field field = AbstractCompleteFormResponseTaskInfoProvider.class.getDeclaredField( "_resourceHistoryService" );
        field.setAccessible( true );
        field.set( provider, resourceHistoryService );

        return provider;
    }
}
