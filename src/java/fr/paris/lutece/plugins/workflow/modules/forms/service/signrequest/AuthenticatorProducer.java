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

import org.apache.commons.lang3.StringUtils;
import org.eclipse.microprofile.config.ConfigProvider;

import fr.paris.lutece.portal.service.util.CryptoService;
import fr.paris.lutece.util.signrequest.AbstractPrivateKeyAuthenticator;
import fr.paris.lutece.util.signrequest.cdi.AbstractSignRequestAuthenticatorProducer;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Named;

/**
 * Produces the authenticators that sign the links of the complete and resubmit form response tasks.
 * <p>
 * The key of a signature is cfg.privateKey when the site sets one. Otherwise, and for the former public default
 * "change me", it is derived from the secret key of the site (CryptoService): it is never a value anyone can read in
 * the sources, and all the instances of a site share it.
 */
@ApplicationScoped
public class AuthenticatorProducer extends AbstractSignRequestAuthenticatorProducer
{
    static final String LEGACY_PUBLIC_PRIVATE_KEY = "change me";
    private static final String CONFIG_PRIVATE_KEY = ".cfg.privateKey";
    private static final String PREFIX_RESUBMIT = "workflow-forms.resubmitFormResponseRequestAuthenticator";
    private static final String PREFIX_COMPLETE = "workflow-forms.completeFormResponseRequestAuthenticator";

    @Produces
    @ApplicationScoped
    @Named( PREFIX_RESUBMIT )
    public AbstractPrivateKeyAuthenticator produceResubmitFormResponseRequestAuthenticator( )
    {
        return produceWithSecretKey( PREFIX_RESUBMIT );
    }

    @Produces
    @ApplicationScoped
    @Named( PREFIX_COMPLETE )
    public AbstractPrivateKeyAuthenticator produceCompleteFormResponseRequestAuthenticator( )
    {
        return produceWithSecretKey( PREFIX_COMPLETE );
    }

    /**
     * Produces the authenticator of a configuration prefix, and gives it a key derived from the secret key of the site
     * when its configuration holds none or the former public default.
     *
     * @param strConfigPrefix
     *            the configuration prefix of the authenticator
     * @return the authenticator
     */
    private AbstractPrivateKeyAuthenticator produceWithSecretKey( String strConfigPrefix )
    {
        AbstractPrivateKeyAuthenticator authenticator = (AbstractPrivateKeyAuthenticator) produceRequestAuthenticator( strConfigPrefix );
        String strConfiguredKey = ConfigProvider.getConfig( ).getOptionalValue( strConfigPrefix + CONFIG_PRIVATE_KEY, String.class ).orElse( null );

        authenticator.setPrivateKey( resolvePrivateKey( strConfiguredKey, strConfigPrefix ) );

        return authenticator;
    }

    /**
     * Gives the key of the signatures of an authenticator: the key the site configured, or a key derived from the
     * secret key of the site when it configured none or kept the former public default.
     *
     * @param strConfiguredKey
     *            the configured key
     * @param strConfigPrefix
     *            the configuration prefix of the authenticator
     * @return the key
     */
    static String resolvePrivateKey( String strConfiguredKey, String strConfigPrefix )
    {
        return isPublicKey( strConfiguredKey ) ? CryptoService.hmacSHA256( strConfigPrefix ) : strConfiguredKey;
    }

    /**
     * Tells whether a configured key cannot sign anything: none, or the default the module used to ship.
     *
     * @param strConfiguredKey
     *            the configured key
     * @return true if the key is missing or public
     */
    static boolean isPublicKey( String strConfiguredKey )
    {
        return StringUtils.isBlank( strConfiguredKey ) || LEGACY_PUBLIC_PRIVATE_KEY.equals( strConfiguredKey.trim( ) );
    }
}
