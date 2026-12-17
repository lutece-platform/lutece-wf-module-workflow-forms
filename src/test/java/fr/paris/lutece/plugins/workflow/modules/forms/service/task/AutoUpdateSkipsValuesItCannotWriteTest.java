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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.FormQuestionResponse;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.QuestionHome;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.plugins.genericattributes.business.Entry;
import fr.paris.lutece.plugins.genericattributes.business.EntryHome;
import fr.paris.lutece.plugins.genericattributes.business.EntryTypeHome;
import fr.paris.lutece.plugins.genericattributes.business.Field;
import fr.paris.lutece.plugins.genericattributes.business.FieldHome;
import fr.paris.lutece.plugins.genericattributes.business.Response;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.IEntryTypeService;
import fr.paris.lutece.plugins.workflow.modules.forms.business.EditFormResponseConfigValue;
import fr.paris.lutece.plugins.workflowcore.service.task.ITask;
import fr.paris.lutece.test.LuteceTestCase;
import jakarta.enterprise.inject.literal.NamedLiteral;
import jakarta.enterprise.inject.spi.CDI;

/**
 * The automatic edition task skips a configured value it cannot write on the response, instead of failing the whole workflow action or writing an
 * answer the form does not offer
 */
public class AutoUpdateSkipsValuesItCannotWriteTest extends LuteceTestCase
{
    private static final int ID_TASK = 987660;
    private static final int ID_FORM = 10;
    private static final int ID_FORM_OTHER = 20;
    private static final int ID_ENTRY_TYPE_RADIO = 1;
    private static final String CHOICE_YES = "yes";

    /**
     * Mono-form: a mapping whose question was removed since (the configuration loads it as null) matches no response and writes nothing
     */
    @Test
    public void testMonoFormMappingOfARemovedQuestionIsSkipped( )
    {
        Question question = new Question( );
        question.setId( 1 );
        question.setCode( "code" );
        FormQuestionResponse questionResponse = new FormQuestionResponse( );
        questionResponse.setQuestion( question );
        EditFormResponseConfigValue configValue = configValue( ID_FORM, null, CHOICE_YES );

        assertTrue( EditFormResponseAutoUpdateTask.findQuestionResponses( List.of( questionResponse ), configValue, false ).isEmpty( ) );
        assertTrue( prepare( configValue, false, formResponse( ID_FORM ), List.of( questionResponse ) ).isEmpty( ) );
    }

    /**
     * Mono-form: a workflow may serve several forms, a value configured on a question of another form does not write on this response
     */
    @Test
    public void testMonoFormMappingOfAnotherFormIsSkipped( )
    {
        EditFormResponseConfigValue configValue = configValue( ID_FORM_OTHER, choiceQuestion( 2, "other_form_question" ), CHOICE_YES );

        assertTrue( prepare( configValue, false, formResponse( ID_FORM ), new ArrayList<>( ) ).isEmpty( ) );
    }

    /**
     * A value none of the choices of the question carries is not written; a choice is written with its field, free text on a question without choice
     * is written as it is
     */
    @Test
    public void testValueNoChoiceCarriesIsSkipped( )
    {
        Question question = choiceQuestion( 3, "choice_question" );

        EditFormResponseConfigValue configValue = configValue( ID_FORM, question, "maybe" );
        assertTrue( prepare( configValue, false, formResponse( ID_FORM ), List.of( questionResponse( question ) ) ).isEmpty( ) );

        configValue.setResponse( CHOICE_YES );
        FormQuestionResponse written = single( prepare( configValue, false, formResponse( ID_FORM ), List.of( questionResponse( question ) ) ) );
        assertNotNull( written );
        assertEquals( CHOICE_YES, written.getEntryResponse( ).get( 0 ).getResponseValue( ) );
        assertSame( question.getEntry( ).getFields( ).get( 1 ), written.getEntryResponse( ).get( 0 ).getField( ) );

        Question textQuestion = new Question( );
        textQuestion.setId( 4 );
        textQuestion.setCode( "text_question" );
        Entry textEntry = new Entry( );
        textEntry.setFields( new ArrayList<>( ) );
        textQuestion.setEntry( textEntry );
        configValue = configValue( ID_FORM, textQuestion, "free text" );
        written = single( prepare( configValue, false, formResponse( ID_FORM ), List.of( questionResponse( textQuestion ) ) ) );
        assertNotNull( written );
        assertEquals( "free text", written.getEntryResponse( ).get( 0 ).getResponseValue( ) );
    }

    /**
     * Multiform: the configuration names a code and holds no question. A response with no answer yet for the code gets one on the question of its own
     * form; a response of a form carrying no question for the code is skipped
     */
    @Test
    public void testMultiformResponseWithoutAnswerYet( )
    {
        Form form = new Form( );
        form.setTitle( "AutoUpdateSkipsValuesItCannotWriteTest" );
        form.setBreadcrumbName( "forms.horizontalBreadcrumb" );
        FormHome.create( form );
        Step step = new Step( );
        step.setTitle( "step" );
        step.setIdForm( form.getId( ) );
        StepHome.create( step );
        Entry entry = new Entry( );
        entry.setTitle( "entry" );
        entry.setEntryType( EntryTypeHome.findByPrimaryKey( ID_ENTRY_TYPE_RADIO ) );
        entry.setIdResource( form.getId( ) );
        entry.setResourceType( "FORMS_FORM" );
        EntryHome.create( entry );
        Field choice = new Field( );
        choice.setParentEntry( entry );
        choice.setCode( IEntryTypeService.FIELD_ANSWER_CHOICE );
        choice.setTitle( CHOICE_YES );
        choice.setValue( CHOICE_YES );
        FieldHome.create( choice );
        Question question = new Question( );
        question.setTitle( "multiform question" );
        question.setCode( "auto_update_multiform_code" );
        question.setColumnTitle( "column" );
        question.setIdEntry( entry.getIdEntry( ) );
        question.setIdStep( step.getId( ) );
        QuestionHome.create( question );
        try
        {
            EditFormResponseConfigValue configValue = new EditFormResponseConfigValue( );
            configValue.setCode( question.getCode( ) );
            configValue.setResponse( CHOICE_YES );

            FormQuestionResponse written = single( prepare( configValue, true, formResponse( form.getId( ) ), new ArrayList<>( ) ) );
            assertNotNull( written );
            assertEquals( question.getId( ), written.getQuestion( ).getId( ) );
            assertEquals( step.getId( ), written.getIdStep( ) );
            assertEquals( CHOICE_YES, written.getEntryResponse( ).get( 0 ).getResponseValue( ) );
            assertEquals( choice.getIdField( ), written.getEntryResponse( ).get( 0 ).getField( ).getIdField( ) );

            assertTrue( prepare( configValue, true, formResponse( form.getId( ) + 1000 ), new ArrayList<>( ) ).isEmpty( ) );
        }
        finally
        {
            QuestionHome.remove( question.getId( ) );
            FieldHome.remove( choice.getIdField( ) );
            EntryHome.remove( entry.getIdEntry( ) );
            StepHome.remove( step.getId( ) );
            FormHome.remove( form.getId( ) );
        }
    }

    private static List<FormQuestionResponse> prepare( EditFormResponseConfigValue configValue, boolean bMultiform, FormResponse formResponse,
            List<FormQuestionResponse> listFormQuestionResponse )
    {
        return task( ).prepareQuestionResponses( configValue, bMultiform, formResponse, new ArrayList<>( listFormQuestionResponse ),
                Collections.newSetFromMap( new IdentityHashMap<>( ) ) );
    }

    private static FormQuestionResponse single( List<FormQuestionResponse> listWritten )
    {
        assertEquals( 1, listWritten.size( ) );
        return listWritten.get( 0 );
    }

    private static EditFormResponseAutoUpdateTask task( )
    {
        ITask task = CDI.current( ).select( ITask.class, NamedLiteral.of( "workflow-forms.editFormResponseAutoUpdateTask" ) ).get( );
        task.setId( ID_TASK );
        return (EditFormResponseAutoUpdateTask) task;
    }

    private static FormResponse formResponse( int nIdForm )
    {
        FormResponse formResponse = new FormResponse( );
        formResponse.setId( 5 );
        formResponse.setFormId( nIdForm );
        return formResponse;
    }

    private static EditFormResponseConfigValue configValue( int nIdForm, Question question, String strResponse )
    {
        Form form = new Form( );
        form.setId( nIdForm );
        EditFormResponseConfigValue configValue = new EditFormResponseConfigValue( );
        configValue.setForm( form );
        configValue.setQuestion( question );
        configValue.setResponse( strResponse );
        return configValue;
    }

    /**
     * A question whose entry offers the choices "no" and "yes", plus a configuration field without code carrying "maybe"
     */
    private static Question choiceQuestion( int nIdQuestion, String strCode )
    {
        Field no = new Field( );
        no.setCode( IEntryTypeService.FIELD_ANSWER_CHOICE );
        no.setValue( "no" );
        Field yes = new Field( );
        yes.setCode( IEntryTypeService.FIELD_ANSWER_CHOICE );
        yes.setValue( CHOICE_YES );
        Field configuration = new Field( );
        configuration.setValue( "maybe" );
        Entry entry = new Entry( );
        entry.setFields( new ArrayList<>( List.of( no, yes, configuration ) ) );
        Question question = new Question( );
        question.setId( nIdQuestion );
        question.setCode( strCode );
        question.setEntry( entry );
        return question;
    }

    private static FormQuestionResponse questionResponse( Question question )
    {
        FormQuestionResponse questionResponse = new FormQuestionResponse( );
        questionResponse.setQuestion( question );
        questionResponse.setIdFormResponse( 5 );
        questionResponse.setEntryResponse( new ArrayList<>( List.of( new Response( ) ) ) );
        return questionResponse;
    }
}
