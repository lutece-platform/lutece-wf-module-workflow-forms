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
package fr.paris.lutece.plugins.workflow.modules.forms.service.task;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.QuestionHome;
import fr.paris.lutece.plugins.workflow.modules.forms.business.EditFormResponseConfig;
import fr.paris.lutece.plugins.workflow.modules.forms.business.EditFormResponseConfigValue;
import fr.paris.lutece.plugins.workflowcore.service.config.ITaskConfigService;
import fr.paris.lutece.plugins.workflowcore.service.task.ITask;
import fr.paris.lutece.test.LuteceTestCase;
import jakarta.enterprise.inject.literal.NamedLiteral;
import jakarta.enterprise.inject.spi.CDI;
import jakarta.inject.Inject;

/**
 * The edition tasks skip what they cannot handle instead of failing the whole workflow action
 */
public class EditionTaskGuardsTest extends LuteceTestCase
{
    private static final int ID_TASK_NEVER_CONFIGURED = 987654;
    private static final int ID_TASK_ORPHAN_ENTRY = 987655;
    private static final int ID_ENTRY_REMOVED = 987654321;

    @Inject
    private IEditFormResponseTaskService _service;

    /**
     * A task never configured offers no question to edit
     */
    @Test
    public void testTaskNeverConfiguredOffersNoQuestion( )
    {
        FormResponse formResponse = new FormResponse( );
        formResponse.setFormId( 1 );
        formResponse.setSteps( new ArrayList<>( ) );

        assertTrue( _service.findQuestionsToEdit( task( "workflow-forms.editFormResponseTask", ID_TASK_NEVER_CONFIGURED ), formResponse ).isEmpty( ) );
    }

    /**
     * An automatic edition task never configured writes nothing and lets the action go on
     */
    @Test
    public void testAutoUpdateNeverConfiguredWritesNothing( )
    {
        assertDoesNotThrow( ( ) -> task( "workflow-forms.editFormResponseAutoUpdateTask", ID_TASK_NEVER_CONFIGURED ).processTask( 1, null, Locale.FRENCH ) );
    }

    /**
     * A configured question whose entry is gone is not offered to the agent
     */
    @Test
    public void testQuestionWithoutEntryIsSkipped( )
    {
        Form form = new Form( );
        form.setTitle( "EditionTaskGuardsTest" );
        form.setBreadcrumbName( "forms.horizontalBreadcrumb" );
        FormHome.create( form );
        Question question = new Question( );
        question.setTitle( "question without entry" );
        question.setCode( "question_without_entry" );
        question.setColumnTitle( "column" );
        question.setIdEntry( ID_ENTRY_REMOVED );
        QuestionHome.create( question );
        ITaskConfigService configService = CDI.current( ).select( ITaskConfigService.class, NamedLiteral.of( "workflow-forms.editFormResponseConfigService" ) )
                .get( );
        try
        {
            EditFormResponseConfigValue configValue = new EditFormResponseConfigValue( );
            configValue.setForm( form );
            configValue.setQuestion( question );
            EditFormResponseConfig config = new EditFormResponseConfig( );
            config.setIdTask( ID_TASK_ORPHAN_ENTRY );
            config.setMultiform( false );
            config.setListConfigValues( new ArrayList<>( List.of( configValue ) ) );
            configService.create( config );

            FormResponse formResponse = new FormResponse( );
            formResponse.setFormId( form.getId( ) );
            formResponse.setSteps( new ArrayList<>( ) );

            assertTrue( _service.findQuestionsToEdit( task( "workflow-forms.editFormResponseTask", ID_TASK_ORPHAN_ENTRY ), formResponse ).isEmpty( ) );
        }
        finally
        {
            configService.remove( ID_TASK_ORPHAN_ENTRY );
            QuestionHome.remove( question.getId( ) );
            FormHome.remove( form.getId( ) );
        }
    }

    private static ITask task( String strBean, int nIdTask )
    {
        ITask task = CDI.current( ).select( ITask.class, NamedLiteral.of( strBean ) ).get( );
        task.setId( nIdTask );
        return task;
    }
}
