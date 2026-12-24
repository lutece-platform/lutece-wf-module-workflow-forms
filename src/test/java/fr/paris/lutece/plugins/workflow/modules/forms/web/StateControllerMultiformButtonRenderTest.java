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
package fr.paris.lutece.plugins.workflow.modules.forms.web;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.StringWriter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import freemarker.cache.FileTemplateLoader;
import freemarker.cache.MultiTemplateLoader;
import freemarker.cache.StringTemplateLoader;
import freemarker.cache.TemplateLoader;
import freemarker.core.HTMLOutputFormat;
import freemarker.template.Configuration;

/**
 * The configuration screens of the state controllers offer the button that applies the multiple forms mode: the switch alone
 * posts no action, and the mode is only saved by the action select_multiform. Only the FreeMarker engine is needed: the core
 * macros are stubbed, a button prints its action.
 */
public class StateControllerMultiformButtonRenderTest
{
    private static final String TEMPLATES_ROOT = "webapp/WEB-INF/templates";
    private static final String TEMPLATE_VALUE = "admin/plugins/workflow/modules/forms/state_control_form_response_value.html";
    private static final String TEMPLATE_VALUE_EXISTS = "admin/plugins/workflow/modules/forms/state_control_form_response_value_exists.html";
    private static final String STUBS = "stubs.ftl";
    private static final String BUTTON_MULTIFORM = "[button apply=select_multiform]";

    /**
     * Renders a state controller screen.
     *
     * @param strTemplate
     *            the template path
     * @param bMultiform
     *            the mode saved in the configuration
     * @return the HTML
     * @throws Exception
     *             if the rendering fails
     */
    private static String render( String strTemplate, boolean bMultiform ) throws Exception
    {
        StringTemplateLoader stubs = new StringTemplateLoader( );
        StringBuilder sbStubs = new StringBuilder( );
        for ( String strMacro : new String [ ] {
                "input", "formGroup", "checkBox", "fieldSet", "inputGroup", "select"
        } )
        {
            sbStubs.append( "<#macro " ).append( strMacro ).append( " attributes...><#nested></#macro>" );
        }
        sbStubs.append( "<#macro button attributes...>[button ${attributes.name!}=${attributes.value!}]</#macro>" );
        stubs.putTemplate( STUBS, sbStubs.toString( ) );

        Configuration cfg = new Configuration( Configuration.VERSION_2_3_0 );
        cfg.setOutputFormat( HTMLOutputFormat.INSTANCE );
        cfg.setAutoEscapingPolicy( Configuration.ENABLE_IF_DEFAULT_AUTO_ESCAPING_POLICY );
        cfg.setTemplateLoader( new MultiTemplateLoader( new TemplateLoader [ ] {
                stubs, new FileTemplateLoader( new File( TEMPLATES_ROOT ) )
        } ) );
        cfg.addAutoInclude( STUBS );

        Map<String, Object> model = new HashMap<>( );
        model.put( "multiform", bMultiform );
        model.put( "form_list", List.of( ) );
        model.put( "code_list", List.of( ) );
        StringWriter writer = new StringWriter( );
        cfg.getTemplate( strTemplate ).process( model, writer );

        return writer.toString( );
    }

    /**
     * Both screens offer the button, whichever mode is saved
     *
     * @throws Exception
     *             if the rendering fails
     */
    @Test
    public void testScreensOfferTheMultiformButton( ) throws Exception
    {
        for ( String strTemplate : new String [ ] {
                TEMPLATE_VALUE, TEMPLATE_VALUE_EXISTS
        } )
        {
            for ( boolean bMultiform : new boolean [ ] {
                    false, true
            } )
            {
                String strHtml = render( strTemplate, bMultiform );

                assertTrue( strHtml.contains( BUTTON_MULTIFORM ), strTemplate + " multiform=" + bMultiform + "\n" + strHtml );
            }
        }
    }
}
