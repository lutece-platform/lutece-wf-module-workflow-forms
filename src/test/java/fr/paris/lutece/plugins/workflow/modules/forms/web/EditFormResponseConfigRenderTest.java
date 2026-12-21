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

import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.workflow.modules.forms.business.EditFormResponseConfigValue;
import freemarker.cache.FileTemplateLoader;
import freemarker.cache.MultiTemplateLoader;
import freemarker.cache.StringTemplateLoader;
import freemarker.cache.TemplateLoader;
import freemarker.core.HTMLOutputFormat;
import freemarker.template.Configuration;

/**
 * The configuration screens of the edition tasks render a mapping whose form or question was removed since: the missing
 * element is described as removed and the row keeps its delete button. In multiple forms mode, they keep the chosen code
 * selected. Only the FreeMarker engine is needed: the core
 * macros are stubbed, the delete button prints its title.
 */
public class EditFormResponseConfigRenderTest
{
    private static final String TEMPLATES_ROOT = "webapp/WEB-INF/templates";
    private static final String TEMPLATE_EDIT = "admin/plugins/workflow/modules/forms/task_edit_form_response_form_config.html";
    private static final String TEMPLATE_AUTO_UPDATE = "admin/plugins/workflow/modules/forms/task_edit_form_response_auto_update_form_config.html";
    private static final String STUBS = "stubs.ftl";
    private static final String REMOVED = "#i18n{module.workflow.forms.task.editFormResponse.config.deletedElement}";
    private static final String STEP_TITLE = "Remaining step";

    /**
     * Renders a configuration screen in single form mode with one mapping whose form and question are gone.
     *
     * @param strTemplate
     *            the template path
     * @return the HTML
     * @throws Exception
     *             if the rendering fails
     */
    private static String renderOrphanMapping( String strTemplate ) throws Exception
    {
        Step step = new Step( );
        step.setTitle( STEP_TITLE );
        EditFormResponseConfigValue mapping = new EditFormResponseConfigValue( );
        mapping.setIdConfigValue( 3 );
        mapping.setStep( step );
        mapping.setResponse( "yes" );

        Map<String, Object> model = new HashMap<>( );
        model.put( "multiform", false );
        model.put( "form_list", List.of( ) );
        model.put( "mapping_list", List.of( mapping ) );

        return render( strTemplate, model );
    }

    /**
     * Renders a configuration screen with the core macros stubbed.
     *
     * @param strTemplate
     *            the template path
     * @param model
     *            the model
     * @return the HTML
     * @throws Exception
     *             if the rendering fails
     */
    private static String render( String strTemplate, Map<String, Object> model ) throws Exception
    {
        StringTemplateLoader stubs = new StringTemplateLoader( );
        StringBuilder sbStubs = new StringBuilder( );
        for ( String strMacro : new String [ ] {
                "input", "formGroup", "checkBox", "fieldSet", "inputGroup", "staticText"
        } )
        {
            sbStubs.append( "<#macro " ).append( strMacro ).append( " attributes...><#nested></#macro>" );
        }
        sbStubs.append( "<#macro button attributes...>[button ${attributes.title!}]</#macro>" );
        sbStubs.append( "<#macro select attributes...>[select ${attributes.name!}=${attributes.default_value!}]</#macro>" );
        stubs.putTemplate( STUBS, sbStubs.toString( ) );

        Configuration cfg = new Configuration( Configuration.VERSION_2_3_0 );
        cfg.setOutputFormat( HTMLOutputFormat.INSTANCE );
        cfg.setAutoEscapingPolicy( Configuration.ENABLE_IF_DEFAULT_AUTO_ESCAPING_POLICY );
        cfg.setTemplateLoader( new MultiTemplateLoader( new TemplateLoader [ ] {
                stubs, new FileTemplateLoader( new File( TEMPLATES_ROOT ) )
        } ) );
        cfg.addAutoInclude( STUBS );

        StringWriter writer = new StringWriter( );
        cfg.getTemplate( strTemplate ).process( model, writer );

        return writer.toString( );
    }

    /**
     * The edition task screen describes the removed form and question
     *
     * @throws Exception
     *             if the rendering fails
     */
    @Test
    public void testEditionScreenDescribesRemovedElements( ) throws Exception
    {
        String strHtml = renderOrphanMapping( TEMPLATE_EDIT );
        String strLabel = REMOVED + " / " + STEP_TITLE + " / " + REMOVED;

        assertTrue( strHtml.contains( strLabel ), strHtml );
        assertTrue( strHtml.contains( "[button #i18n{portal.util.labelDelete} " + strLabel + "]" ), strHtml );
    }

    /**
     * The automatic edition task screen describes the removed form and question and keeps the response
     *
     * @throws Exception
     *             if the rendering fails
     */
    @Test
    public void testAutoUpdateScreenDescribesRemovedElements( ) throws Exception
    {
        String strHtml = renderOrphanMapping( TEMPLATE_AUTO_UPDATE );
        String strLabel = REMOVED + " / " + STEP_TITLE + " / " + REMOVED + " / yes";

        assertTrue( strHtml.contains( strLabel ), strHtml );
        assertTrue( strHtml.contains( "[button #i18n{portal.util.labelDelete} " + strLabel + "]" ), strHtml );
    }

    /**
     * In multiple forms mode, both screens keep the chosen code selected in the code list
     *
     * @throws Exception
     *             if the rendering fails
     */
    @Test
    public void testScreensKeepTheChosenCode( ) throws Exception
    {
        for ( String strTemplate : new String [ ] {
                TEMPLATE_EDIT, TEMPLATE_AUTO_UPDATE
        } )
        {
            Map<String, Object> model = new HashMap<>( );
            model.put( "multiform", true );
            model.put( "code_list", List.of( ) );
            model.put( "mapping_list", List.of( ) );
            model.put( "selected_code", "chosen_code" );

            String strHtml = render( strTemplate, model );

            assertTrue( strHtml.contains( "[select code_select=chosen_code]" ), strTemplate + "\n" + strHtml );
        }
    }
}
