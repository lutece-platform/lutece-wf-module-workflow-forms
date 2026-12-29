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
package fr.paris.lutece.plugins.workflow.modules.forms.service.provider;

import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import java.util.Date;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.apache.commons.lang3.StringUtils;

import fr.paris.lutece.plugins.workflow.modules.forms.service.signrequest.FormResponseLinkSignature;
import fr.paris.lutece.plugins.workflow.service.WorkflowPlugin;
import fr.paris.lutece.plugins.workflow.service.taskinfo.AbstractTaskInfoProvider;
import fr.paris.lutece.plugins.workflowcore.business.resource.ResourceHistory;
import fr.paris.lutece.plugins.workflowcore.service.resource.IResourceHistoryService;
import fr.paris.lutece.portal.service.content.XPageAppService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.util.signrequest.AbstractPrivateKeyAuthenticator;
import fr.paris.lutece.util.url.UrlItem;

public abstract class AbstractCompleteFormResponseTaskInfoProvider extends AbstractTaskInfoProvider
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final RepeatedErrorLog NO_BASE_URL = new RepeatedErrorLog( LOGGER );
    private static final String PROPERTY_URL_RETURN = "workflow-forms.url_return";

    private static final String PROPERTY_BASE_URL_USE_PROPERTY = "workflow-forms.base_url.use_property";
    private static final String PROPERTY_LUTECE_BASE_URL = "lutece.base.url";
    private static final String PROPERTY_LUTECE_PROD_URL = "lutece.prod.url";

    private static final String PARAMETER_ID_HISTORY = "id_history";
    private static final String PARAMETER_ID_TASK = "id_task";
    private static final String PARAMETER_URL_RETURN = "url_return";
    private static final String PARAMETER_SIGNATURE = "signature";
    private static final String PARAMETER_TIMESTAMP = "timestamp";
    private static final String SLASH = "/";

    @Inject
    private IResourceHistoryService _resourceHistoryService;

    @Override
    public String getPluginName( )
    {
        return WorkflowPlugin.PLUGIN_NAME;
    }

    public abstract String getPageName( );

    /**
     * Get the authenticator that signs the link of the task: the one the page of the link ({@link #getPageName( )}) checks the request with. Each
     * page has its own authenticator and its own key, a link signed by another one is refused.
     *
     * @return the authenticator of the page of the task
     */
    protected abstract AbstractPrivateKeyAuthenticator getRequestAuthenticator( );

    @Override
    public String getTaskResourceInfo( int nIdHistory, int nIdTask, HttpServletRequest request )
    {
        ObjectMapper mapper = new ObjectMapper();
        ObjectNode jsonInfos = mapper.createObjectNode();

        String strInfoUrl = StringUtils.EMPTY;

        ResourceHistory resourceHistory = _resourceHistoryService.findByPrimaryKey( nIdHistory );
        if ( resourceHistory != null )
        {
            String strBaseUrl = getBaseUrl( request );

            // Without a base url the marker of the link stays empty: the other markers and the action that uses them still work
            if ( StringUtils.isNotBlank( strBaseUrl ) )
            {
                strInfoUrl = buildInfoUrl( strBaseUrl, nIdHistory, nIdTask );
            }
            else
            {
                // the missing properties are written by getBaseUrl
                LOGGER.debug( "The url of the task {} for the resource history {} is left empty: no base url", nIdTask, nIdHistory );
            }
        }

        String strInfoEntries = getInfoEntries( nIdHistory );

        String strInfoMsg = getInfoMessage( nIdHistory, nIdTask );
        jsonInfos.put(getMarkUrl(), strInfoUrl);
        jsonInfos.put(getMarkMsg(), strInfoMsg);
        jsonInfos.put(getMarkEntries(), strInfoEntries);

        return jsonInfos.toString( );
    }

    /**
     * Build the url of the task
     *
     * @param strBaseUrl
     *            the base url of the site
     * @param nIdHistory
     *            the id of the resource history
     * @param nIdTask
     *            the id of the task
     * @return the url of the task, signed
     */
    private String buildInfoUrl( String strBaseUrl, int nIdHistory, int nIdTask )
    {
        String strTimestamp = Long.toString( new Date( ).getTime( ) );
        // both ids signed as one element, separated: a link is valid for exactly one (id_history, id_task)
        String strSignature = FormResponseLinkSignature.buildSignature( getRequestAuthenticator( ), nIdHistory, nIdTask, strTimestamp );

        StringBuilder sbUrl = new StringBuilder( strBaseUrl );

        if ( !sbUrl.toString( ).endsWith( SLASH ) )
        {
            sbUrl.append( SLASH );
        }

        UrlItem url = new UrlItem( sbUrl.toString( ) + AppPathService.getPortalUrl( ) );
        url.addParameter( XPageAppService.PARAM_XPAGE_APP, getPageName( ) );
        url.addParameter( PARAMETER_ID_HISTORY, nIdHistory );
        url.addParameter( PARAMETER_ID_TASK, nIdTask );
        url.addParameter( PARAMETER_SIGNATURE, strSignature );
        url.addParameter( PARAMETER_TIMESTAMP, strTimestamp );
        url.addParameter( PARAMETER_URL_RETURN, AppPropertiesService.getProperty( PROPERTY_URL_RETURN ) );

        // a plain URL: the templates that print the marker escape it, an entity here would be escaped twice
        return url.getUrl( );
    }

    protected abstract String getInfoEntries( int nIdHistory );

    protected abstract String getInfoMessage( int nIdHistory, int nIdTask );

    protected abstract String getMarkUrl( );

    protected abstract String getMarkMsg( );

    protected abstract String getMarkEntries( );

    /**
     * Get the base url. The link leads to the front office, even when the action is done in the back office, which may have another url.
     * 
     * @param request
     *            the HTTP request
     * @return the base url
     */
    private String getBaseUrl( HttpServletRequest request )
    {
        String strBaseUrl;

        if ( request != null && !isBaseUrlFetchedInProperty( ) )
        {
            strBaseUrl = AppPathService.getProdUrl( request );
        }
        else
        {
            strBaseUrl = AppPropertiesService.getProperty( PROPERTY_LUTECE_BASE_URL );

            if ( StringUtils.isBlank( strBaseUrl ) )
            {
                strBaseUrl = AppPropertiesService.getProperty( PROPERTY_LUTECE_PROD_URL );
            }

            // Without a base url the link of the task cannot be built: name the missing properties in the logs
            if ( StringUtils.isBlank( strBaseUrl ) )
            {
                NO_BASE_URL.warnWithoutException( "url", "The link of a task is left empty in the notifications: the properties " + PROPERTY_LUTECE_BASE_URL + " and "
                        + PROPERTY_LUTECE_PROD_URL + " are both empty (" + PROPERTY_BASE_URL_USE_PROPERTY + "=" + isBaseUrlFetchedInProperty( ) + ")" );
            }
        }

        return strBaseUrl;
    }

    /**
     * Check if the base url must be fetched in the config.properties file or in the request
     * 
     * @return true if it must be fetched in the config.properties file
     */
    private boolean isBaseUrlFetchedInProperty( )
    {
        return Boolean.valueOf( AppPropertiesService.getProperty( PROPERTY_BASE_URL_USE_PROPERTY ) );
    }
}
